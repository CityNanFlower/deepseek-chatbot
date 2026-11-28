package io.github.citynanflower.deepseekchat.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.citynanflower.deepseekchat.ui.ChatViewModel
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.ui.components.DsIcons
import io.github.citynanflower.deepseekchat.ui.components.WhaleMark
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/**
 * 首启登录/填 Key 页：结构照官方登录三页（landing 双胶囊 + 协议勾选 → 表单页 pill + 主键），
 * 内容换成本产品的 API Key 直连（无官方账号体系）。几何取官方同机实测源值：
 * 内容边距 32、pill 52 全圆、主键 48 全圆、landing 胶囊 54、标题 22 W700。
 */
@Composable
fun KeyGatePage(
    vm: ChatViewModel,
    onHelp: () -> Unit,
    onAgreementUser: () -> Unit,
    onAgreementPrivacy: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    var step by remember { mutableStateOf(0) }
    var agreed by remember { mutableStateOf(false) }
    var key by remember { mutableStateOf("") }
    val keyOk = key.trim().startsWith("sk-") && key.trim().length >= 12

    Box(Modifier.fillMaxSize().background(colors.background)) {
        if (step == 0) {
            // 顶右：帮助图标（官方 Contact us 位）
            Icon(
                painter = androidx.compose.ui.res.painterResource(
                    io.github.citynanflower.deepseekchat.R.drawable.ic_ds_help_circle_outline16,
                ),
                contentDescription = tr("帮助与反馈"),
                tint = colors.textTertiary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 48.dp, end = 16.dp)
                    .size(24.dp)
                    .clickable(onClick = onHelp),
            )
            // 居中 logo + 字标（官方 landing 视觉中心 ~38% 屏高）
            Column(
                Modifier.fillMaxWidth().padding(top = 260.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                WhaleMark(size = 56.dp)
                Spacer(Modifier.height(14.dp))
                Text(
                    "ChatBot for DeepSeek",
                    fontSize = (30 * scale).sp,
                    lineHeight = (38 * scale).sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.brand,
                )
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 24.dp),
            ) {
                GateCapsule(
                    text = tr("填入 API Key 开始使用"),
                    icon = { Icon(DsIcons.keyboardCircle, null, tint = Color.White, modifier = Modifier.size(20.dp)) },
                    filled = true,
                    enabled = agreed,
                ) { step = 1 }
                Spacer(Modifier.height(12.dp))
                GateCapsule(
                    text = tr("获取 API Key"),
                    filled = false,
                    enabled = agreed,
                    onClick = {
                        runCatching {
                            uriHandler.openUri("https://platform.deepseek.com/api_keys")
                        }
                    },
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (agreed) colors.textPrimary else Color.Transparent)
                            .border(if (agreed) 0.dp else 1.5.dp, colors.textTertiary, CircleShape)
                            .clickable { agreed = !agreed },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (agreed) Icon(DsIcons.check, null, tint = colors.background, modifier = Modifier.size(11.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            tr("我已阅读并同意"),
                            fontSize = (12 * scale).sp,
                            lineHeight = (18 * scale).sp,
                            color = colors.textTertiary,
                        )
                        AgreementLink(tr("《服务协议》"), colors.textSecondary, colors.textTertiary, onAgreementUser)
                        Text(
                            tr("和", en = "and"),
                            fontSize = (12 * scale).sp,
                            lineHeight = (18 * scale).sp,
                            color = colors.textTertiary,
                        )
                        AgreementLink(tr("《隐私政策》"), colors.textSecondary, colors.textTertiary, onAgreementPrivacy)
                    }
                }
            }
        } else {
            // 表单页：返回圆键 + 居中标题 + pill + 说明 + 主键（官方 phone/code 页同构）
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp, top = 48.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.codeBackground)
                    .clickable { step = 0 },
                contentAlignment = Alignment.Center,
            ) {
                Icon(DsIcons.chevronLeft, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
            }
            Text(
                tr("输入 API Key"),
                fontSize = (22 * scale).sp,
                lineHeight = (30 * scale).sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 132.dp),
            )
            Column(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(top = 190.dp, start = 32.dp, end = 32.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(colors.codeBackground)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = key,
                        onValueChange = { key = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(mask = '*'),
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontSize = (17 * scale).sp,
                            color = colors.textPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            if (key.isEmpty()) {
                                Text("sk-…", fontSize = (17 * scale).sp, color = colors.textTertiary)
                            }
                            inner()
                        },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    tr("Key 仅加密保存在本机，直连官方 API。"),
                    fontSize = (13 * scale).sp,
                    lineHeight = (20 * scale).sp,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(37.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (keyOk) colors.brand else colors.brand.copy(alpha = 0.4f))
                        .clickable(enabled = keyOk) { vm.setApiKey(key.trim()) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tr("开始使用"),
                        fontSize = (16 * scale).sp,
                        lineHeight = (24 * scale).sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun GateCapsule(
    text: String,
    icon: (@Composable () -> Unit)? = null,
    filled: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val alpha = if (enabled) 1f else 0.4f
    Row(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(27.dp))
            .then(
                if (filled) Modifier.background(colors.brand.copy(alpha = alpha))
                else Modifier.border(1.dp, colors.border.copy(alpha = alpha), RoundedCornerShape(27.dp))
            )
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            icon()
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text,
            fontSize = (17 * scale).sp,
            lineHeight = (24 * scale).sp,
            fontWeight = FontWeight.Medium,
            color = if (filled) Color.White.copy(alpha = alpha) else colors.textPrimary.copy(alpha = alpha),
        )
    }
}

/** 填 Key 成功后的一次性引导页（官方登录后 Welcome 页同构：左 logo + 大标题 + 两段说明 + 底部主键）。 */
@Composable
fun OnboardingPage(onStart: () -> Unit) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Box(Modifier.fillMaxSize().background(colors.background)) {
        Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 108.dp)) {
            WhaleMark(size = 56.dp)
            Spacer(Modifier.height(28.dp))
            Text(
                tr("欢迎使用 ChatBot for DeepSeek"),
                fontSize = (28 * scale).sp,
                lineHeight = (36 * scale).sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(36.dp))
            Text(
                tr("本地存储 · 直连开放平台"),
                fontSize = (17 * scale).sp,
                lineHeight = (26 * scale).sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tr("会话与设置仅保存在本机，按你的 API Key 计费。"),
                fontSize = (17 * scale).sp,
                lineHeight = (26 * scale).sp,
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(28.dp))
            Text(
                tr("AI 可能出错"),
                fontSize = (17 * scale).sp,
                lineHeight = (26 * scale).sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tr("内容由 AI 生成，医学、法律、金融等专业领域不代表专家建议，请自行甄别。"),
                fontSize = (17 * scale).sp,
                lineHeight = (26 * scale).sp,
                color = colors.textTertiary,
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 32.dp, end = 32.dp, bottom = 24.dp)
                .height(54.dp)
                .clip(RoundedCornerShape(27.dp))
                .background(colors.brand)
                .clickable(onClick = onStart),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                tr("开始对话"),
                fontSize = (17 * scale).sp,
                lineHeight = (24 * scale).sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
            )
        }
    }
}

/** 协议链接：更深色文字 + 灰色虚线下划线（官方首启协议行样式）。 */
@Composable
private fun AgreementLink(
    text: String,
    textColor: Color,
    lineColor: Color,
    onClick: () -> Unit,
) {
    val scale = LocalFontScale.current
    Text(
        text,
        fontSize = (12 * scale).sp,
        lineHeight = (18 * scale).sp,
        color = textColor,
        modifier = Modifier
            .clickable(onClick = onClick)
            .drawBehind {
                val y = size.height - 1.dp.toPx()
                drawLine(
                    color = lineColor,
                    start = androidx.compose.ui.geometry.Offset(1.dp.toPx(), y),
                    end = androidx.compose.ui.geometry.Offset(size.width - 1.dp.toPx(), y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                        floatArrayOf(3.dp.toPx(), 2.dp.toPx()),
                    ),
                )
            },
    )
}
