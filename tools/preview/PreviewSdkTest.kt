package dev.mh.seerahpori

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import net.bunny.api.BunnyStreamApi
import net.bunny.api.error.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** A public, cookie-free request. Only check provider play data and settings. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class PreviewSdkTest {
    @Test fun previewData() {
        runBlocking(Dispatchers.IO) {
            val course=courses.first()
            val selected=course.preview(course.samples[1])
            val doc=Student.fetch(selected)
            val source=checkNotNull(LessonVideo.from(doc,selected))
            assertEquals(course.samples[1].bn,doc.selectFirst(".learn-player iframe")?.attr("title"))
            val sdk=BunnyStreamApi.create(RuntimeEnvironment.getApplication(),source.library)
            try {
                val response=sdk.videoRepository.fetchVideoPlayData(source.library,source.id,source.token,source.expires)
                val data=checkNotNull(response.getOrNull())
                check(data.isPlayable && source.id==data.video?.id && data.video!!.lengthSeconds>1)
                val settings=sdk.fetchPlayerSettings(source.library,source.id,source.token,source.expires)
                check(settings.getOrNull()!=null)
            } finally {
                sdk.release()
            }
        }
    }
}
