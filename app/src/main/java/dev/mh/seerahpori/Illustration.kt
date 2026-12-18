package dev.mh.seerahpori

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import kotlin.math.*

private fun DrawScope.spark(x: Float, y: Float, w: Float, c: Color) {
    drawPath(Path().apply {
        moveTo(x, y-w); quadraticTo(x+w*.14f,y-w*.1f,x+w*.8f,y)
        quadraticTo(x+w*.12f,y+w*.1f,x,y+w); quadraticTo(x-w*.12f,y+w*.1f,x-w*.8f,y)
        quadraticTo(x-w*.14f,y-w*.1f,x,y-w)
    }, c)
}

private fun DrawScope.minaret(x: Float, y: Float, k: Float, c: Color, trim: Color) {
    translate(x, y) {
        scale(k,k,Offset.Zero) {
            drawRect(c, Offset(-4f,28f), Size(8f,135f))
            drawRect(c, Offset(-2.8f,13f), Size(5.6f,19f))
            drawPath(Path().apply { moveTo(0f,0f);lineTo(3f,14f);lineTo(-3f,14f);close() }, c)
            for (b in listOf(20f, 31f, 46f)) {
                drawRect(c,Offset(-6f,b),Size(12f,2.8f))
                drawLine(trim,Offset(-5f,b),Offset(5f,b),1.1f)
            }
            drawLine(trim, Offset(0f,-4f), Offset(0f,2f),1f)
            drawCircle(trim,1.1f,Offset(0f,-3.5f))
        }
    }
}

private fun DrawScope.dome(x: Float, baseline: Float, w: Float, c: Color, rim: Color) {
    val curve = Path().apply {
        moveTo(x-w,baseline)
        cubicTo(x-w*1.12f,baseline-w*.73f,x-w*.32f,baseline-w*.86f,x,baseline-w*1.27f)
        cubicTo(x+w*.32f,baseline-w*.86f,x+w*1.12f,baseline-w*.73f,x+w,baseline)
        close()
    }
    drawPath(curve, c)
    drawRect(c,Offset(x-w,baseline-.2f),Size(2*w,w*1.5f))
    for (i in -3..3) {
        drawPath(Path().apply {
            moveTo(x,baseline-w*1.26f)
            quadraticTo(x+w*i*.285f,baseline-w*.64f,x+w*i*.255f,baseline)
        },rim.copy(alpha=.32f),style = Stroke(.7f))
    }
    drawLine(rim,Offset(x-w-1,baseline),Offset(x+w+1,baseline),1.5f)
    drawLine(rim,Offset(x,baseline-w*1.5f),Offset(x,baseline-w*1.24f),.85f)
    drawCircle(rim,w*.044f,Offset(x,baseline-w*1.41f))
}

@Composable
fun Skyline(modifier: Modifier) {
    Canvas(modifier) {
        val k = min(size.width/164f,size.height/182f)
        translate(size.width - k*164f,size.height - 182f*k) {
            scale(k,k,Offset.Zero) {
                val sea = Color(0xFF428B77)
                val deep = Color(0xFF063932)
                val accent = Color(0xFFF5CC80)
                val mint = Color(0xFFA9D4BC)
                // An arch, a crescent and a layered evening skyline.
                val arch = Path().apply {
                    moveTo(34f,182f);lineTo(34f,91f)
                    cubicTo(34f,56f,68f,41f,101f,19f)
                    cubicTo(134f,41f,168f,56f,168f,91f);lineTo(168f,182f);close()
                }
                drawPath(arch, Brush.verticalGradient(listOf(Color(0xFF127365),Color(0xFF80AC8B)),18f,182f))
                drawPath(arch,accent.copy(.55f),style = Stroke(.8f))
                scale(1.09f,1.09f, Offset(101f,105f)) {
                    drawPath(arch,accent.copy(.35f),style = Stroke(.6f))
                }
                val moon = Path().apply { addOval(Rect(74f,44f,104f,74f)) }
                val cut = Path().apply { addOval(Rect(82f,38f,110f,67f)) }
                drawPath(Path.combine(PathOperation.Difference,moon,cut),Color(0xFFFFE1A1))
                spark(102f,48f,3.7f,Gold);spark(58f,82f,3.4f,Gold);spark(23f,49f,4.8f,Gold)
                spark(143f,33f,3.2f,Gold);spark(18f,105f,2.8f,mint)
                for (i in 1..25) drawCircle(mint.copy(.72f), if(i%3 == 0) 1f else .6f, Offset(12f+(i*71%149),11f+(i*23%86)))
                minaret(64f,86f,.84f,Color(0xFF73AB91),mint)
                minaret(143f,58f,.91f,Color(0xFF367C6E),mint)
                dome(64f,146f,20f,sea,mint)
                dome(157f,143f,22f,sea,mint)
                minaret(118f,53f,1.12f,Color(0xFFF0D092),Color(0xFFB68243))
                dome(94f,140f,32f,Color(0xFF186255),Color(0xFFD8B976))
                minaret(39f,89f,.98f,Color(0xFF0B4A43),accent)
                for(i in 0..6) dome(26f+i*24,161f,12f,deep,Color(0xFF518573))
                drawRect(deep,Offset(0f,161f),Size(165f,22f))
                drawLine(accent.copy(.75f), Offset(14f,161f), Offset(164f,161f),.7f)
                for (i in 0..9) {
                    val x = 24f+16*i
                    drawPath(Path().apply {
                        moveTo(x-4f,182f);lineTo(x-4f,173f);quadraticTo(x-4f,169f,x,167f)
                        quadraticTo(x+4f,169f,x+4f,173f);lineTo(x+4f,182f)
                    }, if(i%3==1) Color(0xFFCFAD70) else Color(0xFF487862))
                }
                drawRect(Brush.horizontalGradient(listOf(Forest, Color.Transparent), 0f, 43f),
                    Offset(-1f,129f),Size(46f,55f))
            }
        }
    }
}

@Composable
fun Cover(index: Int, width: Int = 66) {
    val background = listOf(Color(0xFFF3DCAC), Color(0xFFB8DCCE),Color(0xFFEBCAC1))[index]
    val ink = listOf(Color(0xFF844122),Color(0xFF144E43),Color(0xFF873F46))[index]
    val cream = Color(0xFFFFF3D1)
    Canvas(Modifier.width(width.dp).aspectRatio(.88f).clip(RoundedCornerShape(13.dp)).background(background)) {
        val k = size.width/72f
        scale(k,k,Offset.Zero) {
            drawCircle(cream.copy(.54f),31f,Offset(36f,60f))
            drawCircle(ink.copy(.22f),31f,Offset(36f,60f),style = Stroke(.75f))
            when (index) {
                0 -> {
                    drawCircle(cream,13f,Offset(44f,26f))
                    minaret(19f,24f,.57f,Color(0xFFB77040),ink)
                    dome(43f,56f,19f,Color(0xFFAB562F),cream)
                    for(i in 0..4) dome(6f+i*15f,69f,7.7f,ink,background)
                    drawRect(ink,Offset(0f,70f),Size(72f,14f))
                    for(i in 0..6) drawRoundRect(background,Offset(4f+10*i,73f), Size(4f,12f),CornerRadius(2f))
                    spark(27f,14f,3.4f,ink);spark(60f,17f,1.8f,ink)
                }
                1 -> {
                    spark(36f,22f,8.7f,ink);spark(21f,26f,3.5f,ink);spark(51f,26f,3.5f,ink)
                    for (sign in listOf(-1f,1f)) scale(sign,1f,Offset(36f,40f)) {
                        drawLine(ink,Offset(21f,68f),Offset(58f,48f),3.4f,StrokeCap.Round)
                        drawPath(Path().apply {
                            moveTo(36f,57f);lineTo(12f,48f);lineTo(12f,32f);quadraticTo(26f,32f,36f,40f);close()
                        },ink)
                        drawPath(Path().apply {
                            moveTo(35f,54f);lineTo(16f,45f);lineTo(16f,30f);quadraticTo(26f,31f,35f,39f);close()
                        },cream)
                        for(i in 0..2) drawLine(ink.copy(.6f),Offset(20f,36f+3*i),Offset(31f,41f+3*i),.9f)
                    }
                }
                2 -> {
                    drawCircle(cream,24f,Offset(36f,41f))
                    for (i in 0..11) rotate(i*30f,Offset(36f,41f)) {
                        drawPath(Path().apply {
                            moveTo(36f,37f);quadraticTo(25f,27f,36f,13f)
                            quadraticTo(47f,27f,36f,37f)
                        },if (i%2==0) ink else Color(0xFFBD7567))
                        drawLine(cream,Offset(36f,35f),Offset(36f,21f),.85f)
                    }
                    drawCircle(cream,7f,Offset(36f,41f));spark(36f,41f,6f,ink)
                    spark(11f,13f,3f,ink);spark(61f,69f,3f,ink)
                }
            }
        }
    }
}
