"""Normal launcher task: read the focused app via shell's accessibility bridge and
send only allowlisted user taps, scrolling, and Back. No instrumentation in this phase.
Ephemeral XML discarded with emulator. No uploads, screenshots or account data.
"""
import base64
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = "dev.mh.seerahpori"
PREVIEW = "Preview shares by learner count"
W = H = 0
PID = None
PHASE = "start"
LAST = None

def adb(*args):
    return subprocess.check_output(["adb", *map(str, args)], timeout=32).decode("utf-8", "replace").strip()

def phase(name):
    global PHASE
    PHASE = name
    print("SEERAH_LAUNCH", name, "pid=", PID, flush=True)

def norm(text):
    return " ".join(text.split())

def labels(n):
    return {norm(line) for key in ("text","content-desc") for line in
            (n.get(key,"").splitlines() + [n.get(key,"")]) if norm(line)}

def bounds(n):
    return tuple(map(int, re.findall(r"-?\d+", n.get("bounds",""))))

def observe():
    global LAST
    pid = adb("shell","pidof",PKG)
    assert pid == PID, "App PID changed at "+PHASE
    focus = [s.strip() for s in adb("shell","dumpsys","window").splitlines() if "mCurrentFocus=" in s]
    assert len(focus)==1 and PKG+"/" in focus[0], "Focused package changed at "+PHASE
    dump = adb("shell","uiautomator","dump","/data/local/tmp/faq-public.xml")
    assert "dumped to:" in dump.lower(), "No accessibility XML at "+PHASE
    tree = ET.fromstring(adb("exec-out","cat","/data/local/tmp/faq-public.xml"))
    nodes = [n for n in tree.iter("node") if n.get("package")==PKG and len(bounds(n))==4]
    assert nodes, "Empty target package tree at "+PHASE
    LAST = (tree,nodes)
    return LAST

def matches(root, text):
    return [n for n in root[1] if norm(text) in labels(n) and
            bounds(n)[2]>bounds(n)[0] and bounds(n)[3]>bounds(n)[1]]

def one(root,text):
    hits = matches(root,text)
    return hits[0] if hits else None

def token(root):
    return tuple((n.get("text"),n.get("content-desc"),n.get("bounds")) for n in root[1])

def wait(text, secs=35):
    end=time.monotonic()+secs
    while time.monotonic()<end:
        root=observe()
        n=one(root,text)
        if n is not None:
            return root,n
        time.sleep(.2)
    raise AssertionError("Expected native label missing at "+PHASE)

def swipe(forward):
    # Scroll inside the LazyColumn, away from toolbar and navigation surfaces.
    ys=[int(H*.80),int(H*.49)]
    if not forward: ys.reverse()
    adb("shell","input","swipe",W//2,ys[0],W//2,ys[1],490)
    time.sleep(.35)

def seek(text,forward=True):
    for direction in [forward,not forward]:
        previous=None
        for _ in range(28):
            root=observe()
            n=one(root,text)
            if n is not None: return root,n
            sig=token(root)
            if sig==previous: break
            previous=sig
            swipe(direction)
    raise AssertionError("Bounded search missed target at "+PHASE)

def click(root,n):
    parents={child:parent for parent in root[0].iter() for child in parent}
    cur=n
    while cur is not None and not (cur.get("clickable")=="true" and cur.get("enabled")=="true"):
        cur=parents.get(cur)
    assert cur is not None, "Label lacks enabled click action at "+PHASE
    # Touch this observed label within its actionable ancestor, not a global first match.
    a,b,c,d=bounds(n)
    x,y=(a+c)//2,(b+d)//2
    left,top,right,bottom=bounds(cur)
    assert left<=x<right and top<=y<bottom and 0<x<W and 0<y<H
    adb("shell","input","tap",x,y)
    time.sleep(.35)

def shelf(title,scroll=True):
    prev=None
    for _ in range(32 if scroll else 10):
        root=observe()
        names=matches(root,title)
        actions=matches(root,PREVIEW)
        if names and actions:
            title_box=bounds(names[0])
            # Same campaign only: nearest following action while title is still visible.
            after=sorted((n for n in actions if bounds(n)[1]>=title_box[3]), key=lambda n:bounds(n)[1])
            if after and all(not (title_box[3]<bounds(n)[1]<bounds(after[0])[1] and PREVIEW in labels(n))
                             for n in actions):
                return root,after[0]
        if not scroll:
            time.sleep(.3)
            continue
        sig=token(root)
        if sig==prev: break
        prev=sig
        swipe(True)
    raise AssertionError("Campaign title and its preview control not co-witnessed at "+PHASE)

def run(oracle):
    global W,H,PID
    dec=lambda s:base64.b64decode(s,validate=True).decode()
    with open(oracle) as f: lines=f.read().splitlines()
    assert len(lines)==7
    title=dec(lines[0])
    rows=[tuple(map(dec,l.split("\t"))) for l in lines[1:]]
    assert len({q for q,_ in rows})==6 and all(q and a for q,a in rows)
    q=lambda i,opened: rows[i][0]+("  −" if opened else "  +")
    W,H=map(int,re.findall(r"(\d+)x(\d+)",adb("shell","wm","size"))[-1])
    adb("shell","am","start","-W","-a","android.intent.action.MAIN","-c","android.intent.category.LAUNCHER","-n",PKG+"/.MainActivity")
    PID=adb("shell","pidof",PKG); assert PID.isdigit()
    phase("focused Bengali Home"); wait("সীরাহ পড়ি");click(*wait("EN"))
    phase("English Home"); wait("Seerahpori");wait("বাংলা");click(*seek("Scholarships"))
    phase("Give shelf"); wait("Give");wait("Public information only. Enrollment, applications, gifts and payments are not performed here.")
    root,n=shelf(title);before=bounds(n)
    print("SEERAH_SHELF selected exact published title and following preview, bounds=",before,flush=True)
    click(root,n);phase("campaign detail header");wait("Scholarship shares");wait(title)
    phase("row 1 default open");seek(q(0,True));seek(rows[0][1])
    click(*seek(q(0,True),False));seek(q(0,False))
    print("SEERAH_MATCH 1 default public Q/A; explicit collapse",flush=True)
    for i in range(1,6):
        phase("open row "+str(i+1))
        click(*seek(q(i,False)))
        seek(q(i,True));seek(rows[i][1])
        seek(q(i-1,False),False)
        print("SEERAH_MATCH",i+1,"exact public Q/A; previous question closed",flush=True)
    phase("whole FAQ exclusive state")
    # Establish the very first row first, then scan overlapping accessible viewports.
    seek(q(0,False),False)
    seen=set(); found_last=False; prev=None
    for _ in range(40):
        root=observe()
        for i,(question,answer) in enumerate(rows):
            if one(root,q(i,i==5)) is not None: seen.add(i)
            assert one(root,q(i,i!=5)) is None, "Unexpected question state"
            if i<5: assert one(root,answer) is None,"Unexpected older answer"
            elif one(root,answer) is not None: found_last=True
        sig=token(root)
        if sig==prev: break
        prev=sig;swipe(True)
    else: raise AssertionError("End of FAQ list not established")
    assert seen==set(range(6)) and found_last,"Incomplete exclusive-state scan"
    phase("Back restores exact selected shelf position")
    adb("shell","input","keyevent","4");wait("Give")
    root,n=shelf(title,False);after=bounds(n)
    print("SEERAH_BACK",before,after,flush=True)
    assert before==after,"Campaign button bounds changed on Back without any scroll"
    adb("shell","input","keyevent","4");wait("Seerahpori")
    phase("PASS: six exact public Q/A, exclusive state, both Back journeys, same focused PID")

if __name__=="__main__":
    try: run(sys.argv[1])
    finally:
        if PID:
            # Scope crash buffer to this single ephemeral package process and allowlist metadata.
            raw=adb("logcat","-b","crash","--pid",PID,"-d","-v","brief")
            fatal=[line for line in raw.splitlines() if any(k in line for k in
                   ("FATAL EXCEPTION","Process: "+PKG,"IllegalArgumentException:","performMeasureAndLayout","AndroidComposeView.dispatchDraw"))]
            print("SEERAH_CRASH phase=",PHASE,"allowlisted_lines=",len(fatal),flush=True)
            for line in fatal[:12]: print(line[:320])
            assert not fatal, "Scoped crash log is not clean"
