package com.example.kiosksmc.features.card.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kiosksmc.R
import com.example.kiosksmc.core.ui.money
import com.example.kiosksmc.features.card.domain.LockerCard
import java.util.Locale

private val CardNavy = Color(0xFF09234E)
private val CardLabel = Color(0xFFC9E4FF)

/** Same artwork as the kiosk's CardVisual and .cardvis styles. */
@Composable
internal fun MemberCard(
    card: LockerCard? = null,
    visible: Boolean = false,
    modifier: Modifier = Modifier,
    toggleBalance: (() -> Unit)? = null,
    openDetails: (() -> Unit)? = null,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val cardWidth = maxWidth
        val shape = MaterialTheme.shapes.medium
        val padding = if (cardWidth < 360.dp) 16.dp else 20.dp
        val content: @Composable () -> Unit = {
            Column(
                Modifier.fillMaxWidth()
                    .heightIn(min = cardWidth / 1.586f)
                    .memberCardBackground()
                    .padding(padding),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = .13f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = .32f)),
                        ) {
                            Box(Modifier.size(33.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    "SL",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-.7).sp,
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "SMART LOCKER",
                                color = CardLabel,
                                fontSize = 8.sp,
                                lineHeight = 11.sp,
                                letterSpacing = 1.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "MEMBER CARD",
                                color = Color.White,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                letterSpacing = 1.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    MemberCardStatus(card, Modifier.widthIn(max = cardWidth * .44f))
                }
                Row(
                    Modifier.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(15.dp),
                ) {
                    GoldChip()
                    ContactlessMark()
                }
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 1.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    CardCaption("CHỦ THẺ")
                    Text(
                        card
                            ?.holderName
                            ?.takeIf { it.isNotBlank() }
                            ?.uppercase(Locale.forLanguageTag("vi-VN")) ?: "CHƯA ĐĂNG NHẬP",
                        color = Color.White,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        letterSpacing = .6.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 1.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        CardCaption("MÃ THẺ")
                        Box(
                            Modifier.heightIn(min = 44.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                card?.id?.let(::displayCardId) ?: "•••• •••• •••• ••••",
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                lineHeight = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier =
                                    Modifier.semantics {
                                        contentDescription =
                                            card?.let { "Mã thẻ ${it.id}" } ?: "Mã thẻ được ẩn"
                                    },
                            )
                        }
                    }
                    Column(
                        Modifier.widthIn(max = cardWidth * .46f),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        CardCaption("SỐ DƯ VÍ")
                        Row(
                            Modifier.heightIn(min = 44.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                if (visible) money(card?.balance) else "••••••",
                                color = Color.White,
                                fontSize = if (card?.balance == null && visible) 12.sp else 16.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (toggleBalance != null)
                                IconButton(
                                    onClick = toggleBalance,
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(
                                        painterResource(
                                            if (visible) R.drawable.ic_eye
                                            else R.drawable.ic_eye_off
                                        ),
                                        contentDescription =
                                            if (visible) "Ẩn số dư" else "Hiện số dư",
                                        tint = CardLabel,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                        }
                    }
                }
            }
        }
        val face =
            Modifier.fillMaxWidth()
                .shadow(
                    8.dp,
                    shape,
                    ambientColor = CardNavy.copy(alpha = .25f),
                    spotColor = CardNavy.copy(alpha = .25f),
                )
        val border = BorderStroke(1.dp, Color.White.copy(alpha = .16f))
        if (openDetails == null)
            Surface(face, shape = shape, color = CardNavy, border = border, content = content)
        else
            Surface(
                openDetails,
                face,
                shape = shape,
                color = CardNavy,
                border = border,
                content = content,
            )
    }
}

internal fun Modifier.memberCardBackground() = drawWithCache {
    val base =
        Brush.linearGradient(
            0f to CardNavy,
            .58f to Color(0xFF1046A3),
            1f to Color(0xFF087CE7),
            start = Offset(0f, size.height),
            end = Offset(size.width, 0f),
        )
    val shade = Brush.verticalGradient(
        .32f to Color.Transparent,
        1f to Color(0xFF031633).copy(alpha = .66f),
    )
    // Coordinates in the same 360 x 227 viewport as card-waves.svg.
    val x = size.width / 360f
    val y = size.height / 227f
    fun wave(shift: Float) = Path().apply {
        moveTo(72f * x, (245f + shift) * y)
        cubicTo(155f * x, (79f + shift) * y, 274f * x, (215f + shift) * y,
            380f * x, (-42f + shift) * y)
    }
    val lines = List(11) { wave(it * 6f) }
    val ribbon = wave(0f).apply {
        lineTo(380f * x, 18f * y)
        cubicTo(274f * x, 275f * y, 155f * x, 139f * y, 72f * x, 305f * y)
        close()
    }
    val ink = Color(0xFF8DEAFF)
    val stroke = Stroke(.8f * x)
    onDrawBehind {
        drawRect(base)
        drawPath(ribbon, ink, alpha = .10f)
        lines.forEach { drawPath(it, ink, alpha = .28f, style = stroke) }
        drawRect(shade)
    }
}

@Composable
internal fun CardCaption(text: String) {
    Text(
        text,
        color = CardLabel,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = .6.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
internal fun MemberCardStatus(card: LockerCard?, modifier: Modifier) {
    val label =
        when {
            card == null -> "SMART CARD"
            card.deletedAt != null -> "Đã lưu trữ"
            else -> lifecycleLabel(card.lifecycle)
        }
    val dot =
        when {
            card == null || card.deletedAt != null -> Color(0xFFA9BACB)
            card.usable -> Color(0xFF45E6A3)
            card.lifecycle in setOf("LOCKED", "REVOKED") -> Color(0xFFFF6D78)
            else -> Color(0xFFFFC65C)
        }
    Surface(
        modifier,
        shape = CircleShape,
        color = CardNavy.copy(alpha = .72f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = .16f)),
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Canvas(Modifier.size(9.dp)) {
                drawCircle(dot.copy(alpha = .14f))
                drawCircle(dot, radius = 2.5.dp.toPx())
            }
            Text(
                label,
                color = Color.White,
                fontSize = 9.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun GoldChip() {
    Canvas(Modifier.size(width = 43.dp, height = 32.dp)) {
        val radius = CornerRadius(6.dp.toPx())
        drawRoundRect(
            Brush.linearGradient(
                0f to Color(0xFFF8E6A6),
                .52f to Color(0xFFC9A95E),
                1f to Color(0xFFF3D880),
            ),
            cornerRadius = radius,
        )
        drawRoundRect(
            Color(0xFFFFF4C5).copy(alpha = .8f),
            cornerRadius = radius,
            style = Stroke(1.dp.toPx()),
        )
        val line = Color(0xFF73541F).copy(alpha = .6f)
        val stroke = .8.dp.toPx()
        for (x in listOf(.34f, .66f)) drawLine(
            line,
            Offset(size.width * x, 0f),
            Offset(size.width * x, size.height),
            stroke,
        )
        drawLine(line, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), stroke)
        drawRect(
            line,
            topLeft = Offset(size.width * .34f, size.height * .25f),
            size = Size(size.width * .32f, size.height * .5f),
            style = Stroke(stroke),
        )
    }
}

@Composable
internal fun ContactlessMark() {
    Canvas(Modifier.size(23.dp)) {
        val scale = size.width / 32f
        val path =
            Path().apply {
                moveTo(9f * scale, 10f * scale)
                cubicTo(14f * scale, 13f * scale, 14f * scale, 19f * scale, 9f * scale, 22f * scale)
                moveTo(15f * scale, 7f * scale)
                cubicTo(
                    22f * scale,
                    12f * scale,
                    22f * scale,
                    20f * scale,
                    15f * scale,
                    25f * scale,
                )
                moveTo(21f * scale, 4f * scale)
                cubicTo(
                    30f * scale,
                    10f * scale,
                    30f * scale,
                    22f * scale,
                    21f * scale,
                    28f * scale,
                )
            }
        drawPath(path, Color(0xFFC3EAFF), style = Stroke(2f * scale, cap = StrokeCap.Round))
    }
}
