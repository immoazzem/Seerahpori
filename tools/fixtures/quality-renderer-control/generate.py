import base64, json, struct, subprocess, hashlib
FPS=12
SECONDS=192
SEG=4
def cmd(args, data=None):
    return subprocess.run(args, input=data, stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=True).stdout
def generate():
    result={}
    for slug, color, w,h in [('high','0x00ff00',640,360),('truth','0xff00ff',426,240),('mistag','0xff00ff',640,360)]:
        video=cmd(['ffmpeg','-v','error','-nostdin','-threads','1','-f','lavfi','-i',f'color=c={color}:s={w}x{h}:r={FPS}','-t',str(SECONDS),'-map','0:v:0','-an','-c:v','libx264','-threads','1','-pix_fmt','yuv420p','-preset','veryfast','-profile:v','baseline','-level:v','3.0','-g',str(FPS*SEG),'-keyint_min',str(FPS*SEG),'-sc_threshold','0','-bf','0','-movflags','frag_keyframe+empty_moov+default_base_moof+skip_trailer','-f','mp4','pipe:1'])
        boxes=[]; off=0
        while off<len(video):
            n,kind=struct.unpack('>I4s',video[off:off+8]); assert n>=8 and off+n<=len(video); boxes.append((kind,off,n)); off+=n
        parts=[off for kind,off,n in boxes if kind==b'moof']
        assert len(parts)==SECONDS//SEG and boxes[0][0]==b'ftyp' and boxes[1][0]==b'moov'
        idx=video.index(b'avcC')+4; assert video[idx]==1
        codec='avc1.'+video[idx+1:idx+4].hex()
        source=f'{slug}.mp4'
        ls=['#EXTM3U','#EXT-X-VERSION:7',f'#EXT-X-TARGETDURATION:{SEG}','#EXT-X-MEDIA-SEQUENCE:0','#EXT-X-PLAYLIST-TYPE:VOD','#EXT-X-INDEPENDENT-SEGMENTS',f'#EXT-X-MAP:URI="{source}",BYTERANGE="{parts[0]}@0"']
        for start,end in zip(parts,parts[1:]+[len(video)]): ls.extend([f'#EXTINF:{SEG}.000,',f'#EXT-X-BYTERANGE:{end-start}@{start}',source])
        ls.append('#EXT-X-ENDLIST')
        probe=json.loads(cmd(['ffprobe','-v','error','-count_frames','-select_streams','v:0','-show_entries','stream=codec_name,width,height,nb_read_frames','-of','json','pipe:0'],video))['streams'][0]
        assert (probe['width'],probe['height'],int(probe['nb_read_frames']))==(w,h,FPS*SECONDS)
        rgb=cmd(['ffmpeg','-v','error','-i','pipe:0','-map','0:v:0','-vframes','1','-vf','scale=1:1:flags=area','-pix_fmt','rgb24','-f','rawvideo','pipe:1'],video)
        r,g,b=rgb; assert (g>210 and r<30 and b<30) if slug=='high' else (r>210 and b>210 and g<30)
        result[slug]={'codec':codec,'probe':probe,'rgb':list(rgb),'sha':hashlib.sha256(video).hexdigest(),'playlist':'\n'.join(ls)+'\n','file':base64.b64encode(video).decode()}
    return result

if __name__=='__main__':
    import argparse, pathlib
    parser=argparse.ArgumentParser(description='Generate silent QA-only HLS controls from original color fields')
    parser.add_argument('new_output_directory', type=pathlib.Path)
    args=parser.parse_args()
    out=args.new_output_directory
    out.mkdir(parents=True, exist_ok=False)
    for slug,x in generate().items():
        (out/(slug+'.mp4')).write_bytes(base64.b64decode(x['file']))
        (out/(slug+'.m3u8')).write_text(x['playlist'],encoding='ascii')
        print(slug,x['probe'],x['rgb'],x['sha'])
        if slug!='high':
            (out/(slug+'-master.m3u8')).write_text(
                '#EXTM3U\n#EXT-X-VERSION:7\n#EXT-X-INDEPENDENT-SEGMENTS\n'
                '#EXT-X-STREAM-INF:BANDWIDTH=128000,RESOLUTION=640x360,CODECS="'+x['codec']+'"\nhigh.m3u8\n'
                '#EXT-X-STREAM-INF:BANDWIDTH=32000,RESOLUTION=426x240,CODECS="'+x['codec']+'"\n'+slug+'.m3u8\n',
                encoding='ascii')
