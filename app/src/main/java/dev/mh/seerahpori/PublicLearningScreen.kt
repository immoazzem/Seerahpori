package dev.mh.seerahpori

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Public homepage snapshot only. Kept in memory for the current visit, never persisted. */
internal class LearningGuideVisit { var guide by mutableStateOf<LearningGuide?>(null) }

@Composable
internal fun PublicLearningPage(
    close: () -> Unit,
    openNative: (String) -> Unit,
    openOfficial: (String) -> Unit,
    position: LazyListState = rememberLazyListState(),
    visit: LearningGuideVisit = remember { LearningGuideVisit() },
    load: () -> LearningGuide = PublicLearning::fetch,
) {
    var revision by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().testTag("learning-guide")) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Glyph.BACK, tr("ফিরুন", "Back"), onClick = close)
            Label(tr("শেখার পরিচিতি", "Learning guide"), 23, FontWeight.Bold, modifier = Modifier.weight(1f))
            IconAction(Glyph.REFRESH, tr("হালনাগাদ", "Refresh")) { visit.guide=null; position.requestScrollToItem(0); revision++ }
        }
        // This remains available when the online layout is unrecognised or the request fails.
        TextButton(onClick = { openOfficial(PublicHelp.ROOT) }, modifier = Modifier.align(Alignment.End).testTag("learning-source")) {
            Label(tr("অফিসিয়াল হোমপেজ দেখুন ↗", "View official homepage ↗"), 13, FontWeight.Medium, Pine)
        }
        key(revision) {
            val data=visit.guide
            if(data==null) {
                Online(PublicHelp.ROOT, {}, { load() }) { fresh->
                    SideEffect { visit.guide=fresh }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize().testTag("learning-list"), state=position,
                    contentPadding = PaddingValues(18.dp, 6.dp, 18.dp, 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        SummaryCard(data.title, data.lead) {
                            if (data.topics.isNotEmpty()) Label(data.topics.joinToString("  ·  "), 14, color = Pine)
                            for ((title, route) in data.actions) {
                                Action(title, Modifier.fillMaxWidth().testTag("learning-" + route.substringAfterLast('/'))) { openNative(route) }
                            }
                        }
                    }
                    if (data.stats.isNotEmpty()) item {
                        SummaryCard(tr("সাইটে প্রকাশিত তথ্য", "Figures published by Seerahpori")) {
                            data.stats.forEach { Label(it, 16, FontWeight.Medium) }
                        }
                    }
                    item {
                        SummaryCard(data.challengeTitle, data.challengeLead) {
                            data.challenges.forEach { challenge ->
                                Label(challenge.title, 16, FontWeight.SemiBold)
                                challenge.points.forEach { Label("• " + it) }
                            }
                        }
                    }
                    item {
                        SummaryCard(data.method.title, data.method.body) {
                            data.method.points.forEach { Label("• " + it) }
                            data.method.catalogLabel?.let { title->
                                Action(title,Modifier.fillMaxWidth().testTag("learning-method-courses")) { openNative(Site.CATALOG) }
                            }
                        }
                    }
                    item {
                        SummaryCard(data.vision.title, data.vision.body) {
                            data.vision.catalogLabel?.let { title->
                                Action(title,Modifier.fillMaxWidth().testTag("learning-vision-courses")) { openNative(Site.CATALOG) }
                            }
                        }
                    }
                    if (data.voices.isNotEmpty()) {
                        item { Label(data.voicesTitle, 19, FontWeight.Bold) }
                        items(data.voices) { quote -> SummaryCard(tr("সাইটে প্রকাশিত শিক্ষার্থীর মতামত", "Learner comment published by Seerahpori"), quote) }
                    }
                    item {
                        Action(tr("প্রশ্ন ও যোগাযোগ", "Questions and contact"), Modifier.fillMaxWidth().testTag("learning-help")) {
                            openNative(PublicHelp.ROOT)
                        }
                    }
                }
            }
        }
    }
}
