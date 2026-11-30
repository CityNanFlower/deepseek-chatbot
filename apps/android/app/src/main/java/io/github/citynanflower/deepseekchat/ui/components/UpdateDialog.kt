package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.citynanflower.deepseekchat.BuildConfig
import io.github.citynanflower.deepseekchat.data.GitHubRelease
import io.github.citynanflower.deepseekchat.data.UpdatePhase
import io.github.citynanflower.deepseekchat.data.UpdateState
import io.github.citynanflower.deepseekchat.ui.DsTokens
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.ui.i18n.AppLanguage
import io.github.citynanflower.deepseekchat.ui.i18n.tr
import io.github.citynanflower.deepseekchat.update.localizedReleaseNotes

/**
 * 更新弹窗：检查/下载/校验/安装权限/失败重试共用。
 * 下载进度用 4dp 胶囊条；错误直接显示在正文，底部给出浏览器兜底。
 */
@Composable
fun UpdateDialog(
    state: UpdateState,
    onDismiss: () -> Unit,
    onSkip: () -> Unit,
    onDownload: () -> Unit,
    onRetry: () -> Unit,
    onBrowser: () -> Unit,
    onOpenPermission: () -> Unit,
) {
    val release: GitHubRelease = state.release ?: return
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val version = state.version.ifBlank {
        release.tagName.removePrefix("v").ifBlank { release.name }
    }
    val note = localizedReleaseNotes(release.body, AppLanguage.current)
        .ifBlank { tr("本次更新包含稳定性改进与界面细节优化。") }

    DSDialog(
        title = tr("发现新版本"),
        onDismiss = onDismiss,
        content = {
            Column(
                Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    tr("最新版本：%s").format(version),
                    fontSize = (DsTokens.fs16 * scale).sp,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                MarkdownText(
                    markdown = note,
                    modifier = Modifier.fillMaxWidth(),
                    variant = MarkdownVariant.Thinking,
                    contentColor = colors.textSecondary,
                )

                if (state.phase == UpdatePhase.Downloading || state.phase == UpdatePhase.Verifying) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        if (state.phase == UpdatePhase.Verifying) tr("正在校验安装包…") else tr("正在下载…"),
                        style = DsCaptionTextStyle(),
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                    val progress = state.progress
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(colors.hover),
                    ) {
                        if (progress != null) {
                            Box(
                                Modifier
                                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(colors.brand),
                            )
                        }
                    }
                }

                if (state.phase == UpdatePhase.PermissionRequired) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        tr("需要在系统设置中允许本应用安装应用，返回后会自动继续。"),
                        style = DsCaptionTextStyle(),
                        color = colors.textSecondary,
                    )
                }

                if (state.phase == UpdatePhase.ReadyToInstall) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        tr("已交给系统安装器，请按系统提示完成安装。"),
                        style = DsCaptionTextStyle(),
                        color = colors.textSecondary,
                    )
                }

                state.error?.let { message ->
                    Spacer(Modifier.height(14.dp))
                    Text(message, style = DsCaptionTextStyle(), color = colors.danger)
                }
            }
        },
        footer = {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
            ) {
                val link: Pair<String, () -> Unit>? = when (state.phase) {
                    UpdatePhase.Available -> tr("跳过此版本") to onSkip
                    UpdatePhase.Error -> tr("前往浏览器下载") to onBrowser
                    else -> null
                }
                link?.let { (label, action) ->
                    Text(
                        label,
                        fontSize = (DsTokens.fs13 * scale).sp,
                        color = colors.brand,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { action() }
                            .padding(vertical = 8.dp),
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (state.phase) {
                        UpdatePhase.Downloading, UpdatePhase.Verifying -> {
                            DsButton(tr("取消"), style = DsButtonStyle.Outlined, onClick = onDismiss)
                        }

                        UpdatePhase.PermissionRequired -> {
                            DsButton(tr("取消"), style = DsButtonStyle.Outlined, onClick = onDismiss)
                            DsButton(tr("去设置"), onClick = onOpenPermission)
                        }

                        UpdatePhase.ReadyToInstall -> {
                            DsButton(tr("关闭"), onClick = onDismiss)
                        }

                        UpdatePhase.Error -> {
                            DsButton(tr("取消"), style = DsButtonStyle.Outlined, onClick = onDismiss)
                            DsButton(tr("重试"), onClick = onRetry)
                        }

                        else -> {
                            DsButton(tr("取消"), style = DsButtonStyle.Outlined, onClick = onDismiss)
                            if (BuildConfig.DEBUG) {
                                DsButton(tr("前往下载"), onClick = onBrowser)
                            } else {
                                DsButton(tr("下载并安装"), onClick = onDownload)
                            }
                        }
                    }
                }
            }
        },
    )
}
