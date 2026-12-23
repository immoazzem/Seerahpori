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
    const context={document:page,location:loc,request:{url,tab,op,...params}};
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

function homeworkAttachmentFixture() {
  const f=fixture('homework'); const {frame,node}=f;
  frame.selectors.set('.hw-task__text',node('task',{},'Write a comment'));
  frame.selectors.set('.hw-form textarea',Object.assign(node('area'),{value:'Answer'}));
  frame.selectors.set('.hw-form__submit',node('submit'));
  return {...f,params:{body:'Answer',link:'',task:'Write a comment'}};
}
test('homework cannot submit without requesting an existing attachment',()=>{
 const {run,frame,node,events,params}=homeworkAttachmentFixture();
 frame.selectors.set('.hw-form input[type=file]',[Object.assign(node('field'),{files:[{name:'homework.png'}]})]);
 assert.equal(run('submit',params).state,'changed'); assert.deepEqual(events,[]);
});
test('unrelated preview cannot satisfy requested homework filename',()=>{
 const {run,frame,node,events,params}=homeworkAttachmentFixture();
 frame.selectors.set('.hw-form input[type=file]',[Object.assign(node('field'),{files:[{name:'stale.png'}]})]);
 frame.selectors.set('.hw-media img,.hw-media audio,.hw-media__preview,.hw-media__remove',node('preview'));
 assert.equal(run('submit',{...params,file:'homework.png'}).state,'changed'); assert.deepEqual(events,[]);
});
test('preview-only homework without requested file fails closed',()=>{
 const {run,frame,node,events,params}=homeworkAttachmentFixture();
 frame.selectors.set('.hw-media img,.hw-media audio,.hw-media__preview,.hw-media__remove',node('preview'));
 assert.equal(run('submit',params).state,'changed'); assert.deepEqual(events,[]);
 assert.equal(run('submit',{...params,file:'homework.png'}).state,'changed'); assert.deepEqual(events,[]);
});
test('multiple homework files cannot match a single requested filename',()=>{
 const {run,frame,node,events,params}=homeworkAttachmentFixture();
 frame.selectors.set('.hw-form input[type=file]',[Object.assign(node('field'),{files:[{name:'homework.png'},{name:'unexpected.png'}]})]);
 assert.equal(run('submit',{...params,file:'homework.png'}).state,'changed'); assert.deepEqual(events,[]);
});
test('homework exact single requested filename is permitted by name guard only',()=>{
 const {run,frame,node,events,params}=homeworkAttachmentFixture();
 frame.selectors.set('.hw-form input[type=file]',[Object.assign(node('field'),{files:[{name:'homework.png'}]})]);
 assert.equal(run('submit',{...params,file:'homework.png'}).state,'clicked'); assert.deepEqual(events,['submit']);
});
test('text-only homework with no attachments remains permitted',()=>{
 const {run,events,params}=homeworkAttachmentFixture();
 assert.equal(run('submit',params).state,'clicked'); assert.deepEqual(events,['submit']);
});
