// Run only in an authenticated lesson or a known public preview. Keep the provider's
// own iframe and its progress events in their original page. Never read stream URLs.
(() => {
  if (location.protocol !== "https:" || !["www.seerahpori.com","seerahpori.com"].includes(location.host)) return false;
  if (!/^\/learn\/[\w-]+\/[\w-]+\/?$|^\/courses\/[\w-]+\/preview\/[\w-]+\/?$/.test(location.pathname)) return false;
  const holder = document.querySelector("main .learn-player");
  const frame = holder && holder.querySelector("iframe");
  if (!frame) return false;
  const origin = new URL(frame.src,location.href).origin;
  if (!["https://iframe.mediadelivery.net","https://player.mediadelivery.net","https://player.bunny.net"].includes(origin)) return false;
  if (window.__studyPanel && window.__studyPanel.frame === frame) return true;
  const style = document.createElement("style");
  style.textContent = [
    "html,body{margin:0!important;padding:0!important;background:#000!important;overflow:hidden!important;height:100%!important}",
    "body .sp-parent,body.sp-parent{display:block!important;position:static!important;transform:none!important;animation:none!important;padding:0!important;margin:0!important;max-width:none!important;overflow:visible!important}",
    "body.sp-parent .sp-parent>:not(.sp-parent):not(.learn-player),body.sp-parent>:not(.sp-parent){display:none!important}",
    "body.sp-parent .learn-player,body.sp-parent .learn-player iframe{display:block!important;position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;aspect-ratio:auto!important;padding:0!important;margin:0!important;border:0!important;overflow:hidden!important;border-radius:0!important;z-index:1!important}",
    "body.sp-parent .learn-player::before,body.sp-parent .learn-player::after{display:none!important}"
  ].join("\n");
  for(let node=holder.parentElement;node && node!==document.documentElement;node=node.parentElement) node.classList.add("sp-parent");
  document.head.appendChild(style);
  const state = {seconds:0,duration:0,rate:1,ended:false,connected:false,playing:false};
  // Player.js uses a JSON postMessage protocol. Match the sender, origin and event.
  function send(method,value){
    const msg={context:"player.js",version:"0.0.11",method,listener:"sp-"+(method==="addEventListener"?value:method)};
    if(value!==undefined) msg.value=value;
    frame.contentWindow.postMessage(JSON.stringify(msg),origin);
  }
  const subscribe=()=>{
    ["timeupdate","play","pause","ended","seeked","playbackratechange"].forEach(event=>send("addEventListener",event));
    send("getCurrentTime"); send("getDuration");
  };
  function listen(event){
    if(event.source!==frame.contentWindow || event.origin!==origin) return;
    let m=event.data;
    try { if(typeof m==="string") m=JSON.parse(m); } catch(e) { return; }
    if(!m || m.context!=="player.js")return;
    const v=m.value;
    if(m.event==="ready"){ subscribe(); return; }
    if(m.listener && !String(m.listener).startsWith("sp-")) return;
    switch(m.event) {
      case "play": state.playing=true; state.ended=false; break;
      case "pause": state.playing=false; break;
      case "ended": state.ended=true; state.playing=false; break;
      case "getDuration": if(Number.isFinite(v)) state.duration=v; break;
      case "getCurrentTime": if(Number.isFinite(v)) state.seconds=v; break;
      case "playbackratechange": if(Number.isFinite(v)) state.rate=v; break;
      case "timeupdate": case "seeked":
        if(v && Number.isFinite(v.seconds)) state.seconds=v.seconds;
        if(v && Number.isFinite(v.duration)) state.duration=v.duration;
        break;
      default: return;
    }
    state.connected=true;
  }
  if(window.__studyPanel)window.removeEventListener("message",window.__studyPanel.listen);
  window.__studyPanel={frame,listen,state,send};
  window.addEventListener("message",listen);
  frame.addEventListener("load",subscribe,{once:true});
  subscribe();
  return true;
})()
