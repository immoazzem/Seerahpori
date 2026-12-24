// One call per UI action. Only operate on the currently selected lesson and panel.
(function lessonTools(request) {
  'use strict';
  const q = (node, sel) => node && node.querySelector(sel);
  const all = (node, sel) => Array.from(node.querySelectorAll(sel));
  const text = el => (el?.innerText || '').trim().slice(0, 9000);
  const enabled = el => !!el && !el.disabled && el.getAttribute('aria-disabled') !== 'true';
  const denied = {state:'changed'};
  if (location.origin + location.pathname !== request.url || location.search || location.hash) return denied;
  if (q(document, '#login-page-title-contact,#login-page-title')) return {state:'login'};
  const current = q(document, 'a.learn-outline__lesson.is-current[href]');
  if (current && current.href !== request.url) return denied;
  if (!['notes','homework','ask','quiz'].includes(request.tab)) return denied;
  const tabs = all(document, '.class-tabs__bar [role=tab]');
  if (request.op==='discover') {
    const found=tabs.map(t=>(t.getAttribute('aria-controls') || '').split('-panel-').pop());
    return {state:'ok',tabs:found};
  }
  const tab = tabs.find(t => (t.getAttribute('aria-controls') || '').endsWith('-panel-' + request.tab));
  const wait = {state:'wait'};
  if (!tab) return request.op==='read' ? wait : denied;
  if (tab.getAttribute('aria-selected') !== 'true') {
    if (request.op !== 'read' || !enabled(tab)) return denied;
    tab.click();
    return wait;
  }
  const p = document.getElementById(tab.getAttribute('aria-controls'));
  if (!p || p.hidden || p.getAttribute('role')!=='tabpanel') return wait;
  const root = q(p,{notes:'.note-panel',homework:'.hw-panel',ask:'.chat',quiz:'.quiz'}[request.tab]);
  if (!root) return wait;
  const head = q(p.parentElement,'.class-tabs__head');
  const snap = {state:'ok',status:text(q(head,'p')||head),error:text(q(p,
    '[role=alert],.hw-form__error,.chat__error,.note-panel__error,.quiz__error'))};
  const setText = (el,value) => {
    if (!enabled(el) || el.readOnly || typeof value !== 'string' ||
        (el.maxLength>0 && value.length>el.maxLength)) return false;
    const ctor = el.tagName==='TEXTAREA' ? HTMLTextAreaElement : HTMLInputElement;
    Object.getOwnPropertyDescriptor(ctor.prototype,'value').set.call(el,value);
    el.dispatchEvent(new Event('input',{bubbles:true}));
    el.dispatchEvent(new Event('change',{bubbles:true}));
    return el.value===value;
  };
  const click = el => {
    if (!enabled(el)) return denied;
    el.click();
    return {state:'clicked'};
  };
  function items(list,skip) {
    return list ? Array.from(list.children).filter(e=>!e.matches(skip)).map(text).filter(Boolean).slice(-80) : [];
  }
  if (request.tab === 'quiz') {
    const dots=all(p,'button.quiz-step__dot');
    const card=q(p,'.quiz-q') || (q(p,'.quiz-q__text') && p);
    const choices=all(p,'label.quiz-opt').slice(0,12);
    const next=q(p,'button.quiz-step__next,button.quiz__submit,button.quiz-step__submit');
    const back=q(p,'button.quiz-step__back');
    const again=all(p,'button').find(b=>/আবার (কুইজ|চেষ্টা)|পুনরায় কুইজ|retake|try again/i.test(text(b)));
    const at=dots.findIndex(d=>d.classList.contains('is-current'));
    const question=text(q(card,'.quiz-q__text'));
    const label=text(next);
    const submit=next && /জমা|সাবমিট|submit|finish/i.test(label);
    const step=next && /পরের প্রশ্ন|পরবর্তী প্রশ্ন|next/i.test(label);
    const options=choices.map(c=>text(q(c,'.quiz-opt__text')));
    const finalView=!card && !!(again || q(root,'.quiz-result,.quiz__result,.quiz-results,.quiz-review'));
    Object.assign(snap,{at,total:dots.length,question,options,progress:text(q(p,'.quiz__progress')),
      selected:choices.findIndex(c=>q(c,'input[type=radio]')?.checked),
      answered:dots.map(d=>d.classList.contains('is-answered') || d.classList.contains('is-done')),
      jumps:dots.map(enabled), back:enabled(back),next:enabled(next) && step && !submit && at>=0 && at+1<dots.length,
      submit:!!submit && enabled(next),restart:enabled(again),label,confirmed:finalView,
      result:!card ? text(root) : ''});
    if (request.op==='read') return snap;
    if (request.op==='restart') return finalView && request.confirmed===true && request.restart===true &&
      !!snap.result && request.result===snap.result ? click(again) : denied;
    if (at<0 || at!==request.at || !question || question!==request.question ||
        JSON.stringify(options)!==JSON.stringify(request.options)) return denied;
    if (request.op==='select') {
      const option=q(choices[request.index],'input[type=radio]');
      return option && options[request.index] ? click(option) : denied;
    }
    if (request.op==='jump' && request.index!==at) return click(dots[request.index]);
    if (request.op==='back') return click(back);
    if (request.op==='next' && snap.next) return click(next);
    if (request.op==='submit' && snap.submit && request.submit===true && label===request.label &&
        snap.total===request.total && snap.selected===request.selected &&
        JSON.stringify(snap.answered)===JSON.stringify(request.answered)) return click(next);
    return denied;
  }
  const hw=request.tab==='homework';
  const note=request.tab==='notes';
  const area=q(p, hw ? '.hw-form textarea' : note ? '.note-panel__input' : '.chat__input');
  const link=hw ? q(p,'.hw-form input[type=url]') : null;
  const send=q(p,hw ? '.hw-form__submit' : note ? '.note-panel__add' : '.chat__send:not(.is-mic)');
  snap.canWrite=enabled(area) && !area.readOnly;
  snap.ready=enabled(send);
  if (hw) {
    snap.linkAllowed=enabled(link) && !link.readOnly;
    snap.task=text(q(p,'.hw-task__text'));
    snap.hint=text(q(p,'.hw-form__hint'));
    snap.result=!q(p,'.hw-form') ? text(root) : '';
    snap.confirmed=!!snap.result && !/এখনো জমা|not submitted/i.test(snap.status) &&
      /জমা দেওয়া হয়েছে|জমা দিয়েছেন|জমা হয়েছে|জমা দিয়েছেন|submitted|graded|মূল্যায়ন করা হয়েছে/i.test(snap.status+' '+snap.result);
    snap.image=!!q(p,'.hw-media input[type=file][accept*="image"],.hw-form input[accept*=".jpg"]');
    snap.audio=!!q(p,'.hw-media input[type=file][accept*="audio"],.hw-form input[accept*=".mp3"]');
  } else {
    const list=q(p,note ? '.note-list' : '.chat__list');
    snap.entries=items(list,'.note-list__title,.note-list__empty,.chat__empty,.chat__typing,script,style,[hidden]');
    snap.empty=text(q(p,note ? '.note-list__empty' : '.chat__empty-title'));
  }
  if (request.op==='read') return snap;
  if (!snap.canWrite || (hw && (!snap.task || snap.task!==request.task))) return denied;
  // A known staged File is stronger evidence than a filename or a preview element.
  // Never submit a preexisting/ambiguous attachment or a partially staged upload.
  const attachmentFields = () => all(p,'.hw-form input[type=file],.hw-media input[type=file]');
  const preview = () => q(p,'.hw-media img,.hw-media audio,.hw-media__preview,.hw-media__remove');
  const stagedKey=Symbol.for('study.attachment');
  const readyKey=Symbol.for('study.attachment.ready');
  const attachmentId = request.attachmentId;
  const validId = id => typeof id==='string' && /^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/.test(id);
  if (request.op==='prepare') {
    if (hw && (preview() || attachmentFields().some(i=>i.files?.length || i[stagedKey] || i[readyKey]))) return denied;
    if (!setText(area,request.body)) return denied;
    if (hw && (link ? !setText(link,request.link) : !!request.link)) return denied;
    return {state:'prepared'};
  }
  if (request.op==='attach' && hw) {
    const type=request.mime;
    const isImage=['image/jpeg','image/png','image/webp'].includes(type);
    if (!isImage && !['audio/mpeg','audio/mp4','audio/x-m4a','audio/ogg','audio/wav','audio/x-wav','audio/aac','audio/webm','audio/3gpp'].includes(type)) return denied;
    const field=q(p,isImage?'.hw-media input[type=file][accept*="image"],.hw-form input[accept*=".jpg"]':
      '.hw-media input[type=file][accept*="audio"],.hw-form input[accept*=".mp3"]');
    const fields=attachmentFields();
    if (!enabled(field) || field.type!=='file' || !fields.includes(field) || !validId(attachmentId)) return denied;
    if (preview() || fields.some(i=>i.files?.length || i[readyKey] || (i!==field && i[stagedKey]))) return denied;
    const {size,offset,filename}=request;
    if (!Number.isInteger(size) || size<1 || size>(isImage?5:12)*1024*1024 ||
        !Number.isInteger(offset) || offset<0 || offset>=size || !/^homework\.[a-z0-9]+$/.test(filename)) return denied;
    if (!offset) {
      if (field[stagedKey]) return denied;
      field[stagedKey]={offset:0,size,type,filename,attachmentId,chunks:[]};
    }
    const file=field[stagedKey];
    if (!file || file.offset!==offset || file.size!==size || file.type!==type ||
        file.filename!==filename || file.attachmentId!==attachmentId) return denied;
    const raw=atob(request.data);
    if (!raw.length || raw.length>96*1024 || offset+raw.length>size) return denied;
    const bytes=new Uint8Array(raw.length);
    for (let i=0;i<bytes.length;i++) bytes[i]=raw.charCodeAt(i);
    file.chunks.push(bytes);
    file.offset+=bytes.length;
    if (file.offset<size) return {state:'prepared'};
    delete field[stagedKey];
    const transfer=new DataTransfer();
    transfer.items.add(new File(file.chunks,filename,{type}));
    field.files=transfer.files;
    if (field.files?.length!==1 || field.files[0].name!==filename ||
        field.files[0].type!==type || field.files[0].size!==size) return denied;
    const selected=field.files[0];
    field[readyKey]={file:selected,attachmentId,filename,type,size};
    field.dispatchEvent(new Event('change',{bubbles:true}));
    // A website may consume the input and show a preview only. That protocol
    // needs verification before it is safe to submit from native controls.
    if (field.files?.length!==1 || field.files[0]!==selected) return denied;
    return {state:'prepared'};
  }
  if (request.op==='submit' && area.value===request.body && (link?.value||'')===request.link) {
    if (hw) {
      const fields=attachmentFields();
      if (fields.some(i=>i[stagedKey])) return denied;
      const occupied=fields.filter(i=>i.files?.length || i[readyKey]);
      if (!request.file) {
        if (attachmentId || request.mime || request.size || occupied.length || preview()) return denied;
      } else {
        if (!validId(attachmentId) || occupied.length!==1) return denied;
        const field=occupied[0], receipt=field[readyKey], actual=field.files?.[0];
        if (!enabled(field) || field.files?.length!==1 || !receipt || !actual ||
            receipt.file!==actual || receipt.attachmentId!==attachmentId ||
            receipt.filename!==request.file || receipt.type!==request.mime || receipt.size!==request.size ||
            actual.name!==request.file || actual.type!==request.mime || actual.size!==request.size ||
            !enabled(send)) return denied;
        // Consume the staged receipt before clicking, so the same attachment
        // cannot be dispatched a second time after an uncertain response.
        delete field[readyKey];
      }
    }
    return click(send);
  }
  return denied;
})
