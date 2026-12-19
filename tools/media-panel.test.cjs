// Run with node --test tools/media-panel.test.cjs. No account or live video required.
const test = require('node:test')
const assert = require('node:assert/strict')
const vm = require('node:vm')
const fs = require('node:fs')
const path = require('node:path')
const script = fs.readFileSync(path.join(__dirname, '../app/src/main/assets/media-panel.js'), 'utf8')
const host = 'https://iframe.mediadelivery.net'
const lesson = 'https://www.seerahpori.com/learn/course-a/lesson-01'

function fixture(url=lesson, src=host+'/embed/1/example') {
  const requests = [], events = new Map()
  const node = () => {
    const classes = new Set()
    return { isConnected:true,
      classList:{ add:k=>classes.add(k),remove:k=>classes.delete(k),contains:k=>classes.has(k) },
      remove(){this.isConnected=false},
      addEventListener(k,fn){events.set(k,fn)},
      removeEventListener(k,fn){if(events.get(k)===fn)events.delete(k)}
    }
  }
  const parent=node(), w=node()
  let frame
  function replace() {
    if(frame) frame.isConnected=false
    frame=Object.assign(node(),{src,contentWindow:{postMessage(msg,origin){
      assert.equal(origin,host)
      requests.push(JSON.parse(msg))
    }},getBoundingClientRect:()=>({width:412,height:232,left:0,top:0,bottom:232,right:412})})
  }
  replace()
  const holder={parentElement:parent,contains:f=>f===frame,querySelector:()=>frame}
  const document={querySelector:q=>q==='main .learn-player'?holder:null,
    createElement:node,head:{appendChild(){}}}
  const context={URL,document,location:new URL(url),window:w,innerWidth:412,innerHeight:232,
    getComputedStyle:()=>({visibility:'visible'})}
  function emit(event,value,origin=host,source=frame.contentWindow){
    events.get('message')({origin,source,data:JSON.stringify({context:'player.js',event,value})})
  }
  return {bind:()=>vm.runInNewContext(script,context),player:()=>w.__studyPanel,requests,emit,replace,
    reload:()=>events.get('load')()}
}

test('binding and page load alone do not report playback',()=>{
  const f=fixture()
  assert.equal(f.bind(),true)
  assert.equal(f.player().sample().connected,false)
  f.reload()
  assert.equal(f.player().sample().connected,false)
  assert.ok(f.requests.some(r=>r.method==='getDuration'))
  assert.ok(f.requests.every(r=>r.method!=='play'))
})
test('late provider replies, play, pause, and error',()=>{
  const f=fixture()
  f.bind()
  f.emit('getDuration',403)
  assert.equal(f.player().sample().connected,true)
  f.player().send('play')
  assert.equal(f.requests.at(-1).method,'play')
  f.emit('play')
  f.emit('timeupdate',{seconds:7.8,duration:403})
  assert.equal(f.player().sample().playing,true)
  assert.equal(f.player().sample().seconds,7.8)
  f.emit('pause')
  assert.equal(f.player().sample().playing,false)
  f.emit('error',{message:'unavailable'})
  assert.equal(f.player().sample().failed,true)
  f.reload()
  assert.equal(f.player().sample().failed,false)
  assert.equal(f.player().sample().connected,false)
})
test('frame replacement invalidates the old source and forces a new handshake',()=>{
  const f=fixture()
  f.bind()
  const previous=f.player()
  f.emit('play')
  f.replace()
  assert.equal(previous.sample(),null)
  assert.equal(f.bind(),true)
  f.emit('play',null,host,previous.frame.contentWindow)
  assert.equal(f.player().sample().playing,false)
  f.emit('play',null,'https://unrelated.example')
  assert.equal(f.player().sample().playing,false)
  f.emit('play')
  assert.equal(f.player().sample().playing,true)
})
test('login pages and untrusted frames never receive commands',()=>{
  for(const f of [fixture('https://www.seerahpori.com/login'),fixture('https://other.example/learn/a/b'),
    fixture(lesson,'https://iframe.mediadelivery.net.other.example/embed/1/example')]) {
    assert.equal(f.bind(),false)
    assert.equal(f.requests.length,0)
  }
})
