// Run with node --test tools/*.test.cjs. The Android test exercises real DOM events.
const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');
const source = fs.readFileSync(path.join(__dirname,'../app/src/main/assets/lesson-tools.js'),'utf8');
const url = 'https://example.invalid/learn/course/lesson';
const location = Object.freeze({origin:'https://example.invalid',pathname:'/learn/course/lesson',search:'',hash:''});

function fixture(tab='quiz') {
  const events=[];
  function node(name,attrs={},innerText='') {
    const selectors = new Map();
    return {innerText, attrs, selectors, classList:new Set(),
      getAttribute: key=>attrs[key] ?? null,
      querySelector: key=>selectors.get(key) ?? null,
      querySelectorAll: key=>selectors.get(key) ?? [],
      click:()=>events.push(name)};
  }
  const page=node('page');
  const frame=node('frame',{'role':'tabpanel'});
  const toggle=node('toggle',{'aria-controls':'x-panel-'+tab,'aria-selected':'true'});
  const root=node('content');
  page.selectors.set('.class-tabs__bar [role=tab]',[toggle]);
  page.getElementById=id=>id==='x-panel-'+tab ? frame : null;
  frame.selectors.set({quiz:'.quiz',notes:'.note-panel',ask:'.chat',homework:'.hw-panel'}[tab],root);
  const run=(op='read',params={},loc=location)=>{
    const context={document:page,location:loc,request:{url,tab,op,...params},
      atob,File:class {
        constructor(chunks,name,{type}) {this.name=name;this.type=type;this.size=chunks.reduce((n,b)=>n+b.length,0)}
      },DataTransfer:class {
        constructor(){this.files=[];this.items={add:file=>this.files.push(file)}}
      },Event:class {},HTMLTextAreaElement:class {set value(v){this.value=v}},
      HTMLInputElement:class {set value(v){this.value=v}}};
    return JSON.parse(JSON.stringify(vm.runInNewContext(source+'(request)',context)));
  };
  return {node,page,frame,toggle,root,events,run};
}

test('reject another lesson, fragments, query parameters, and a login redirect without a click',()=>{
  const {run,events,page,node}=fixture('ask');
  assert.equal(run('read',{url:url+'2'}).state,'changed');
  assert.equal(run('read',{},{...location,hash:'#other'}).state,'changed');
  assert.equal(run('read',{},{...location,search:'?active=others'}).state,'changed');
  assert.equal(run('read',{},{...location,origin:'https://different.invalid'}).state,'changed');
  page.selectors.set('a.learn-outline__lesson.is-current[href]',{href:url+'2'});
  assert.equal(run('read').state,'changed');
  page.selectors.set('#login-page-title-contact,#login-page-title',node('login'));
  assert.equal(run('submit').state,'login');
  assert.deepEqual(events,[]);
});

test('only a read may activate another tab, and a hidden panel cannot submit',()=>{
  const {run,events,toggle,frame}=fixture('notes');
  assert.deepEqual(run('discover').tabs,['notes']);
  toggle.attrs['aria-selected']='false';
  assert.equal(run('submit').state,'changed');
  toggle.disabled=true;
  assert.equal(run('read').state,'changed');
  toggle.disabled=false;
  assert.equal(run('read').state,'wait');
  toggle.attrs['aria-selected']='true';
  frame.hidden=true;
  assert.equal(run('submit').state,'wait');
  assert.deepEqual(events,['toggle']);
});

test('teacher microphone control is never mistaken for a text send button',()=>{
  const {run,events,frame,node}=fixture('ask');
  const input=Object.assign(node('area'),{value:'Question'});
  frame.selectors.set('.chat__input',input);
  frame.selectors.set('.chat__send',node('record'));
  assert.equal(run('submit',{body:'Question',link:''}).state,'changed');
  const send=node('send');
  frame.selectors.set('.chat__send:not(.is-mic)',send);
  send.disabled=true;
  assert.equal(run('submit',{body:'Question',link:''}).state,'changed');
  send.disabled=false;
  assert.equal(run('submit',{body:'Other question',link:''}).state,'changed');
  assert.deepEqual(events,[]);
  assert.equal(run('submit',{body:'Question',link:''}).state,'clicked');
  assert.deepEqual(events,['send']);
});

test('reject changed homework, unexpected attachment types and missing files',()=>{
  const {run,events,frame,node}=fixture('homework');
  frame.selectors.set('.hw-task__text',node('task',{},'Write a comment'));
  frame.selectors.set('.hw-form textarea',Object.assign(node('area'),{value:'Answer'}));
  frame.selectors.set('.hw-form__submit',node('submit'));
  const params={body:'Answer',link:'',task:'Write a comment'};
  assert.equal(run('prepare',{...params,task:'Previous task'}).state,'changed');
  assert.equal(run('attach',{...params,mime:'application/octet-stream'}).state,'changed');
  assert.equal(run('submit',{...params,file:'homework.png'}).state,'changed');
  assert.deepEqual(events,[]);
});

test('the last quiz step cannot advance with Next or submit a stale selection',()=>{
  const {run,events,frame,node}=fixture();
  const card=node('card');
  const dot=node('current');
  dot.classList={contains:cl=>cl==='is-current'};
  const next=node('finish',{},'Next');
  const choice=node('label');
  const radio=node('radio');
  choice.selectors.set('.quiz-opt__text',node('text',{},'Choice'));
  choice.selectors.set('input[type=radio]',radio);
  card.selectors.set('.quiz-q__text',node('text',{},'Example question'));
  frame.selectors.set('.quiz-q',card);
  frame.selectors.set('button.quiz-step__dot',[dot]);
  frame.selectors.set('label.quiz-opt',[choice]);
  frame.selectors.set('button.quiz-step__next,button.quiz__submit,button.quiz-step__submit',next);
  const last=run();
  assert.equal(last.next,false);
  assert.equal(run('next',last).state,'changed');
  assert.equal(run('select',{...last,index:0,options:['Old choice']}).state,'changed');
  assert.equal(run('select',{...last,index:0,question:'Changed'}).state,'changed');
  next.innerText='জমা দিন';
  assert.equal(run('submit',last).state,'changed');
  const review=run();
  assert.equal(review.submit,true);
  next.attrs['aria-disabled']='true';
  assert.equal(run('submit',review).state,'changed');
  assert.deepEqual(events,[]);
  delete next.attrs['aria-disabled'];
  assert.equal(run('submit',review).state,'clicked');
  assert.deepEqual(events,['finish']);
});


// The native app stages a selected File, not a name or an ambiguous media preview.
function homeworkFixture() {
  const f=fixture('homework');
  const {frame,node}=f;
  const image=Object.assign(node('image'),{type:'file',files:[],dispatchEvent:()=>{}});
  const audio=Object.assign(node('audio'),{type:'file',files:[],dispatchEvent:()=>{}});
  const fields=[image,audio];
  frame.selectors.set('.hw-task__text',node('task',{},'Write a comment'));
  frame.selectors.set('.hw-form textarea',Object.assign(node('area'),{value:'Answer',tagName:'TEXTAREA',dispatchEvent:()=>{}}));
  frame.selectors.set('.hw-form__submit',node('submit'));
  frame.selectors.set('.hw-media input[type=file][accept*="image"],.hw-form input[accept*=".jpg"]',image);
  frame.selectors.set('.hw-media input[type=file][accept*="audio"],.hw-form input[accept*=".mp3"]',audio);
  frame.selectors.set('.hw-form input[type=file]',fields);
  frame.selectors.set('.hw-form input[type=file],.hw-media input[type=file]',fields);
  const params={body:'Answer',link:'',task:'Write a comment'};
  const file={...params,file:'homework.png',filename:'homework.png',mime:'image/png',size:6,
      attachmentId:'12345678-1234-4234-8234-123456789abc'};
  const stage=()=> {
    assert.equal(f.run('attach',{...file,offset:0,data:'QUJD'}).state,'prepared');
    assert.equal(f.run('attach',{...file,offset:3,data:'REVG'}).state,'prepared');
  };
  return {...f,image,audio,fields,params,file,stage};
}

test('homework text-only submit rejects a stale selected file',()=>{
  const {run,image,params,events}=homeworkFixture();
  image.files=[{name:'old.png',size:12,type:'image/png'}];
  assert.equal(run('submit',params).state,'changed');
  assert.deepEqual(events,[]);
});

test('homework rejects preview-only attachment, even with expected filename',()=>{
  const {run,frame,node,file,events}=homeworkFixture();
  frame.selectors.set('.hw-media img,.hw-media audio,.hw-media__preview,.hw-media__remove',node('preview'));
  assert.equal(run('submit',file).state,'changed');
  assert.deepEqual(events,[]);
});

test('homework rejects a same-name file that was never staged by Android',()=>{
  const {run,image,file,events}=homeworkFixture();
  image.files=[{name:'homework.png',size:6,type:'image/png'}];
  assert.equal(run('submit',file).state,'changed');
  assert.deepEqual(events,[]);
});

test('homework rejects a replacement File object with the same name, MIME and size',()=>{
  const {run,image,file,stage,events}=homeworkFixture();
  stage();
  image.files=[{name:'homework.png',size:6,type:'image/png'}];
  assert.equal(run('submit',file).state,'changed');
  assert.deepEqual(events,[]);
});

test('homework rejects a second file on another input after staging the chosen file',()=>{
  const {run,audio,file,stage,events}=homeworkFixture();
  stage();
  audio.files=[{name:'old.mp3',size:12,type:'audio/mpeg'}];
  assert.equal(run('submit',file).state,'changed');
  assert.deepEqual(events,[]);
});

test('homework rejects changed attachment attempt identity',()=>{
  const {run,file,stage,events}=homeworkFixture();
  stage();
  assert.equal(run('submit',{...file,attachmentId:'99999999-9999-4999-8999-999999999999'}).state,'changed');
  assert.deepEqual(events,[]);
});

test('homework permits exact staged file once only',()=>{
  const {run,file,stage,events}=homeworkFixture();
  stage();
  assert.equal(run('submit',file).state,'clicked');
  assert.equal(run('submit',file).state,'changed');
  assert.deepEqual(events,['submit']);
});

test('homework cannot submit text while a staged upload is incomplete',()=>{
  const {run,params,file,events}=homeworkFixture();
  assert.equal(run('attach',{...file,offset:0,data:'QUJD'}).state,'prepared');
  assert.equal(run('submit',params).state,'changed');
  assert.deepEqual(events,[]);
});

test('quiz grading rejects a changed selection or answer status after review',()=>{
  const {run,events,frame,node}=fixture();
  const card=node('card');
  const dot=node('current');
  const classes=new Set(['is-current','is-answered']);
  dot.classList={contains:cl=>classes.has(cl)};
  const next=node('finish',{},'Submit');
  const choice=node('label');
  const radio=Object.assign(node('radio'),{checked:true});
  choice.selectors.set('.quiz-opt__text',node('text',{},'Choice'));
  choice.selectors.set('input[type=radio]',radio);
  card.selectors.set('.quiz-q__text',node('text',{},'Example question'));
  frame.selectors.set('.quiz-q',card);
  frame.selectors.set('button.quiz-step__dot',[dot]);
  frame.selectors.set('label.quiz-opt',[choice]);
  frame.selectors.set('button.quiz-step__next,button.quiz__submit,button.quiz-step__submit',next);
  const review=run();
  radio.checked=false;
  assert.equal(run('submit',review).state,'changed');
  radio.checked=true;
  classes.delete('is-answered');
  assert.equal(run('submit',review).state,'changed');
  classes.add('is-answered');
  frame.selectors.set('button.quiz-step__dot',[dot,Object.assign(node('other'),{classList:{contains:()=>false}})]);
  assert.equal(run('submit',review).state,'changed');
  frame.selectors.set('button.quiz-step__dot',[dot]);
  assert.equal(run('submit',review).state,'clicked');
  assert.deepEqual(events,['finish']);
});

test('quiz retake rejects a different final result from the reviewed state',()=>{
  const {run,events,frame,root,node}=fixture();
  const again=node('retake',{},'Try again');
  frame.selectors.set('button',[again]);
  root.innerText='Score 2';
  const review=run();
  assert.equal(review.confirmed,true);
  root.innerText='Score 3';
  assert.equal(run('restart',review).state,'changed');
  assert.equal(run('restart',run()).state,'clicked');
  assert.deepEqual(events,['retake']);
});

test('homework text-only submit rejects a stale preview even without file input',()=>{
  const {run,frame,node,params,events}=homeworkFixture();
  frame.selectors.set('.hw-media img,.hw-media audio,.hw-media__preview,.hw-media__remove',node('preview'));
  assert.equal(run('submit',params).state,'changed');
  assert.deepEqual(events,[]);
});

test('homework rejects chunks belonging to a different attachment attempt',()=>{
  const {run,file,events}=homeworkFixture();
  assert.equal(run('attach',{...file,offset:0,data:'QUJD'}).state,'prepared');
  assert.equal(run('attach',{...file,offset:3,data:'REVG',attachmentId:'99999999-9999-4999-8999-999999999999'}).state,'changed');
  assert.deepEqual(events,[]);
});

test('homework text-only submit without media remains available',()=>{
  const {run,params,events}=homeworkFixture();
  assert.equal(run('submit',params).state,'clicked');
  assert.deepEqual(events,['submit']);
});

test('homework rejects unexpected attachment metadata with no requested file',()=>{
  const {run,params,file,events}=homeworkFixture();
  assert.equal(run('submit',{...params,mime:file.mime,size:file.size,attachmentId:file.attachmentId}).state,'changed');
  assert.deepEqual(events,[]);
});

test('homework refuses to start an upload when an unrelated preview already exists',()=>{
  const {run,frame,node,file,events}=homeworkFixture();
  frame.selectors.set('.hw-media img,.hw-media audio,.hw-media__preview,.hw-media__remove',node('preview'));
  assert.equal(run('attach',{...file,offset:0,data:'QUJD'}).state,'changed');
  assert.deepEqual(events,[]);
});

test('homework refuses a site that clears the file and leaves a preview',()=>{
  const {run,image,frame,node,file,events}=homeworkFixture();
  image.dispatchEvent=()=> {
    image.files=[];
    frame.selectors.set('.hw-media img,.hw-media audio,.hw-media__preview,.hw-media__remove',node('preview'));
  };
  assert.equal(run('attach',{...file,offset:0,data:'QUJD'}).state,'prepared');
  assert.equal(run('attach',{...file,offset:3,data:'REVG'}).state,'changed');
  assert.equal(run('submit',file).state,'changed');
  assert.deepEqual(events,[]);
});

test('homework refuses stale files before setting a new draft',()=>{
  const {run,image,params,events}=homeworkFixture();
  image.files=[{name:'old.png',size:12,type:'image/png'}];
  assert.equal(run('prepare',params).state,'changed');
  assert.deepEqual(events,[]);
});

test('homework rejects changed MIME or size in the final reviewed command',()=>{
  const {run,file,stage,events}=homeworkFixture();
  stage();
  assert.equal(run('submit',{...file,mime:'image/jpeg'}).state,'changed');
  assert.equal(run('submit',{...file,size:7}).state,'changed');
  assert.equal(run('submit',file).state,'clicked');
  assert.deepEqual(events,['submit']);
});
