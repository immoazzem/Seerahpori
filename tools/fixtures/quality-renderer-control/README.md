# Synthetic quality control

These are original solid colors, not recordings. No sound, course material, identifying data, keys or real accounts. They are outside every Android source set. The fixture exists only to characterize the pinned Android player. The initial high representation is green. Both manual-low representations are magenta, with an identical advertised 426×240 ceiling: the honest rendition is actually 426×240, and the intentionally misstated rendition is actually 640×360. The source files have 2,304 H.264 frames each, 12 fps, plain fragmented MP4, 48 aligned four-second fragments, no DRM and no audio. The two test presentations share the same high stream.

Generate into a new directory: `python3 generate.py path/to/new-directory`. ffprobe checks every decoded frame count and the source dimensions; FFmpeg decodes the first frame for an independent RGB reference. Exact encoder bytes vary by FFmpeg build. Checked-in SHA256 / first RGB:

* high.mp4: `9a99c61c37b1fc0b988409e05ca080c9c57f7539ba2006268e9909c6bbfa14bb`, 640×360, RGB 1,255,2
* truth.mp4: `32fff43cb38eaf15d6be7f7c0a3b98a38d112d6cd11b1a6f270848136ebca147`, 426×240, RGB 255,0,255
* mistag.mp4: `ff45624c28027459fb551147ea63dc4ed7f4c7ca8b15fec28cca8ba01adc8f61`, 640×360, RGB 253,1,252
