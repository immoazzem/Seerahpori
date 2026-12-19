// Preserve the original, authorized player and the site's own progress listeners.
(() => {
  if (location.protocol !== "https:" || !["www.seerahpori.com","seerahpori.com"].includes(location.host)) return false;
  if (!/^\/learn\/[\w-]+\/[\w-]+\/?$|^\/courses\/[\w-]+\/preview\/[\w-]+\/?$/.test(location.pathname)) return false;
  const holder = document.querySelector("main .learn-player");
  const frame = holder && holder.querySelector("iframe");
  if (!frame) return false;
  const provider = new URL(frame.src,location.href);
  const origin = provider.origin;
  if (provider.username || provider.password || !["https://iframe.mediadelivery.net","https://player.mediadelivery.net","https://player.bunny.net"].includes(origin)) return false;
  const old = window.__studyPanel;
  if (old && old.frame === frame && old.current()) return true;
  if (old) old.dispose();
  const style = document.createElement("style");
  style.textContent = [
    "html,body{margin:0!important;padding:0!important;background:#102a25!important;overflow:hidden!important;height:100%!important}",
    "body .sp-parent,body.sp-parent{display:block!important;position:static!important;transform:none!important;animation:none!important;padding:0!important;margin:0!important;max-width:none!important;overflow:visible!important}",
    "body.sp-parent .sp-parent>:not(.sp-parent):not(.learn-player),body.sp-parent>:not(.sp-parent){display:none!important}",
    "body.sp-parent .learn-player{display:block!important;position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;aspect-ratio:auto!important;padding:0!important;margin:0!important;border:0!important;overflow:hidden!important;border-radius:0!important;z-index:1!important}",
    "body.sp-parent .learn-player iframe{display:block!important;position:absolute!important;inset:0!important;width:100%!important;height:100%!important;margin:0!important;border:0!important;max-width:none!important;max-height:none!important}",
    "body.sp-parent .learn-player::before,body.sp-parent .learn-player::after{display:none!important}"
  ].join("\n");
  const parents = [];
  for(let node=holder.parentElement;node && node!==document.documentElement;node=node.parentElement) {
    parents.push(node);
    node.classList.add("sp-parent");
  }
  document.head.appendChild(style);
  frame.loading = "eager";
  const current = () => frame.isConnected && frame.src===provider.href && holder.contains(frame) &&
      style.isConnected && parents.every(n=>n.classList.contains("sp-parent"));
  const initial = () => ({seconds:0,duration:0,rate:1,ended:false,connected:false,playing:false,failed:false});
  const state = initial();
  let subscribed = false;
  let lastQuery = 0;
  function send(method,value){
    if(!current() || !frame.contentWindow) return;
    const msg={context:"player.js",version:"0.0.11",method,listener:"sp-"+(method==="addEventListener"?value:method)};
    if(value!==undefined) msg.value=value;
    frame.contentWindow.postMessage(JSON.stringify(msg),origin);
  }
  // The document can finish before the embedded player, or after its one-time ready event.
  function query(){
    lastQuery=Date.now();
    send("getDuration"); send("getCurrentTime"); send("getPaused");
  }
  function subscribe(){
    if(subscribed) return;
    subscribed=true;
    ["timeupdate","play","pause","ended","seeked","playbackratechange","error"].forEach(event=>send("addEventListener",event));
  }
  function loaded(){
    subscribed=false;
    Object.assign(state,initial());
    send("addEventListener","ready");
    query();
  }
  function listen(event){
    if(!current() || event.source!==frame.contentWindow || event.origin!==origin) return;
    let m=event.data;
    try { if(typeof m==="string") m=JSON.parse(m); } catch(e) { return; }
    if(!m || m.context!=="player.js")return;
    const v=m.value;
    if(m.event==="ready"){ subscribe(); query(); return; }
    if(m.listener && !String(m.listener).startsWith("sp-")) return;
    switch(m.event) {
      case "error": state.failed=true; state.playing=false; return;
      case "play": state.playing=true; state.ended=false; state.failed=false; break;
      case "pause": state.playing=false; break;
      case "ended": state.ended=true; state.playing=false; break;
      case "getPaused": if(typeof v!=="boolean")return; state.playing=!v; break;
      case "getDuration": if(!Number.isFinite(v)||v<=0)return; state.duration=v; break;
      case "getCurrentTime": if(!Number.isFinite(v)||v<0)return; state.seconds=v; break;
      case "playbackratechange": if(!Number.isFinite(v))return; state.rate=v; break;
      case "timeupdate": case "seeked":
        if(!v || !Number.isFinite(v.seconds))return;
        state.seconds=v.seconds;
        if(Number.isFinite(v.duration))state.duration=v.duration;
        break;
      default: return;
    }
    subscribe();
    state.connected=true;
  }
  function sample(){
    if(!current()) return null;
    if(!state.failed && Date.now()-lastQuery>(state.connected?5000:1000)) query();
    const rect=frame.getBoundingClientRect();
    return Object.assign({},state,{
      visible:rect.width>0 && rect.height>0 && rect.right>0 && rect.bottom>0 &&
        rect.left<innerWidth && rect.top<innerHeight && getComputedStyle(frame).visibility!=="hidden",
      done:!!document.querySelector('.learn-outline__lesson.is-current.is-done')
    });
  }
  function dispose(){
    window.removeEventListener("message",listen);
    frame.removeEventListener("load",loaded);
    parents.forEach(n=>n.classList.remove("sp-parent"));
    style.remove();
  }
  window.__studyPanel={frame,listen,state,send,current,sample,dispose};
  window.addEventListener("message",listen);
  frame.addEventListener("load",loaded);
  loaded();
  return true;
})()
