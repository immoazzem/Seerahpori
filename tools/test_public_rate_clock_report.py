import unittest
from public_rate_clock_report import window

def points(rate='2.0', media=4000):
    return [dict(wall=str(1000+j*200), raw=str(media*j//10), sdk=str(media*j//10),
                 sdkRate=rate, nativeRate=rate, state='READY', playing='true',
                 sdkPlaying='true', pwr='true', suppression='0', loading='true')
            for j in range(11)]

class WindowTests(unittest.TestCase):
    def test_full_rate_with_concurrent_buffer_download_is_valid(self):
        self.assertEqual(window(points(), [(1250, 'loading:true')])['verdict'], 'matched')
    def test_rebuffer_entirely_between_green_polls_is_not_ready(self):
        events = [(1251, 'state:BUFFERING'), (1261, 'state:READY')]
        self.assertEqual(window(points(), events)['verdict'], 'interrupted')
    def test_audio_underrun_without_buffering_flag_counts(self):
        self.assertEqual(window(points(), [(1700, 'audio-underrun:69760/363/86')])['verdict'], 'interrupted')
    def test_seek_invalidates_rate_even_if_elapsed_looks_correct(self):
        self.assertEqual(window(points(), [(1312, 'discontinuity:1/old:600/new:900')])['verdict'], 'interrupted')
    def test_wrong_real_parameter_is_not_accepted(self):
        ps = points()
        ps[5]['nativeRate'] = '1.0'
        self.assertEqual(window(ps, [])['verdict'], 'interrupted')
    def test_requested_rate_does_not_make_slow_clock_pass(self):
        self.assertEqual(window(points(media=2000), [])['verdict'], 'outside-rate')
    def test_original_22_percent_is_strict(self):
        self.assertEqual(window(points(media=3120), [])['verdict'], 'outside-rate')
        self.assertEqual(window(points(media=3121), [])['verdict'], 'matched')
    def test_stall_event_outside_target_window_does_not_change_result(self):
        self.assertEqual(window(points(), [(999, 'playing:false')])['verdict'], 'matched')
    def test_short_window_is_never_evidence(self):
        ps=points()
        ps[-1]['wall']='2900'
        self.assertEqual(window(ps, [])['verdict'], 'interrupted')
    def test_reported_stop_or_position_reversal_prevents_pass(self):
        ps=points()
        ps[5]['raw']=ps[5]['sdk']='0'
        self.assertEqual(window(ps, [])['verdict'], 'interrupted')


def artificial_trace(*, startup=0, event_in_first=None, first_media=4000):
    rows=[]
    def item(kind, body): rows.append(f'RATE_TRACE {len(rows)} {kind} {body}')
    def event(name, t): item('EV', f'{name} generated={t}')
    def sample(name, wall, pos, playing=True):
        yes='true' if playing else 'false'
        item('S',f'{name} wall={wall} raw={pos} sdk={pos} sdkRate=2.0 nativeRate=2.0 '+
             f'state=READY playing={yes} sdkPlaying={yes} pwr={yes} suppression=0')
    event('parameters:2.0/pitch:1.0',80)
    sample('before-play:2.0',100,0,False)
    event('pwr:true:1',101)
    start=100+startup
    pos=0
    for i in (1,2,3):
        media=first_media if i==1 else 4000
        sample(f'start:2.0:{i}',start,pos)
        if i==1 and event_in_first is not None: event(event_in_first,start+110)
        for j in range(10): sample(f'poll:2.0:{i}:{j}',start+200*(j+1),pos+media*(j+1)//10)
        start+=2000
        pos+=media
        sample(f'end:2.0:{i}',start,pos)
    item('ALL',f'target=2.0 playTapToLastWallMs={start-100} playTapToLastRawMs={pos}')
    sample('paused:2.0',start+10,pos,False)
    return '\n'.join(rows)

class TraceTests(unittest.TestCase):
    def test_consistent_three_continuous_windows(self):
        from public_rate_clock_report import analyze
        out=analyze(artificial_trace())
        self.assertEqual(out['status'],'verified')
        self.assertEqual(out['play_to_end']['media_ms'],12000)
    def test_long_startup_is_not_deducted_from_wall(self):
        from public_rate_clock_report import analyze
        out=analyze(artificial_trace(startup=3000))
        self.assertEqual(out['first_continuous_window'],'matched')
        self.assertEqual(out['play_to_end']['wall_ms'],9000)
        self.assertEqual(out['status'],'held')
    def test_do_not_pick_fastest_clean_window(self):
        from public_rate_clock_report import analyze
        out=analyze(artificial_trace(first_media=2850))
        self.assertTrue(out['play_to_end']['retained_threshold'])
        self.assertEqual(out['first_continuous_window'],'outside-rate')
        self.assertEqual(out['status'],'held')
    def test_interrupted_window_reported_even_with_later_matching_clocks(self):
        from public_rate_clock_report import analyze
        out=analyze(artificial_trace(event_in_first='audio-underrun:69760/363/86'))
        self.assertEqual(out['windows'][0]['verdict'],'interrupted')
        self.assertEqual(out['audio_underruns'],1)
        self.assertEqual(out['status'],'verified')
    def test_missing_evidence_is_not_a_clean_run(self):
        from public_rate_clock_report import analyze
        text=artificial_trace().splitlines()
        del text[8]
        with self.assertRaises(ValueError): analyze('\n'.join(text))

if __name__ == '__main__':
    unittest.main()
