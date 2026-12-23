package com.auravu.meter.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.auravu.meter.BuildConfig
import com.auravu.meter.model.MeterConfig

const val AURAVU_GITHUB_URL = "https://github.com/jarod1sun/AuraVU"
const val AURAVU_RELEASES_URL = "https://github.com/jarod1sun/AuraVU/releases"
const val AURAVU_AUTHOR_X_HANDLE = "@jarodsun"
const val AURAVU_AUTHOR_X_URL = "https://x.com/jarodsun"

/**
 * In-app About & User Guide dialog presenting version info, Hi-Fi meter mode
 * instructions, desktop calibration tips, author X (@jarodsun), and GitHub links.
 */
@Composable
fun AboutDialog(
    config: MeterConfig,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val accent = config.activePrimary

    fun openUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        } catch (_: Exception) {
            clipboard.setText(AnnotatedString(url))
            Toast.makeText(context, "已复制链接：$url", Toast.LENGTH_SHORT).show()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 660.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xF510151E))
                .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(20.dp))
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "AuraVU 拾音表",
                            color = Color(0xFFF2F7FC),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent.copy(alpha = 0.2f))
                                .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                color = accent,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = "桌面 Hi-Fi 音频响度与示波仪表 · MIT 开源协议",
                        color = Color(0xFF93A5B8),
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭",
                        tint = Color(0xFFEAF2FA)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = Color(0x22FFFFFF))
            Spacer(modifier = Modifier.height(10.dp))

            // Scrollable guide & links
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AboutSectionTitle("软件简介", accent)
                Text(
                    text = "AuraVU 专为无表头的桌面 Hi-Fi 解码/功放系统打造，通过手机麦克风实时拾取环境声场，提供高精度模拟 VU 表、双声道 LED 电平柱、多频段 FFT 频谱仪、ITU-R BS.1770 LUFS 响度计及复古 CRT 示波器显示。",
                    color = Color(0xFFD2DFEE),
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )

                AboutSectionTitle("仪表模式与操作指南", accent)
                GuideItem("沉浸桌面 & 极简表盘", "轻触表盘空白处可隐藏/呼出顶部控制栏，支持横竖屏切换与屏幕常亮；在调谐台可开启「极简纯净表盘」隐藏数字角标，呈现纯物理表头观感。")
                GuideItem("一键快速校准", "在调谐台「动态与设置」中提供「一键校准 0 VU」与「标定环境底噪」，自动匹配不同手机麦克风灵敏度并记住上次校准值。")
                GuideItem("桌面省电模式", "长时间桌面放置可开启「桌面省电模式」，自动降帧至 30fps 并在静音 3 秒后休眠重计算以降低发热与耗电，有声音即瞬间唤醒。")
                GuideItem("一键截图晒图", "点击顶部相机图标可自动隐藏顶部控制条，截取纯净仪表画面并直接呼出系统分享。")

                AboutSectionTitle("作者与开源仓库", accent)

                // Links Card: X (@jarodsun) + GitHub Repo + Releases
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x24FFFFFF))
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Author X (@jarodsun)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openUrl(AURAVU_AUTHOR_X_URL) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AlternateEmail,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "作者 X (Twitter)",
                                    color = Color(0xFFF2F7FC),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "$AURAVU_AUTHOR_X_HANDLE  ·  $AURAVU_AUTHOR_X_URL",
                                    color = accent,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(AURAVU_AUTHOR_X_HANDLE))
                                    Toast.makeText(context, "已复制 $AURAVU_AUTHOR_X_HANDLE", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "复制 X 账号",
                                    tint = Color(0xFFB4C4D4),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "打开 X 主页",
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = Color(0x1EFFFFFF))

                    // GitHub Repository
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openUrl(AURAVU_GITHUB_URL) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GitHub 项目主页",
                                color = Color(0xFFF2F7FC),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = AURAVU_GITHUB_URL,
                                color = accent,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(AURAVU_GITHUB_URL))
                                    Toast.makeText(context, "已复制 GitHub 仓库地址", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "复制地址",
                                    tint = Color(0xFFB4C4D4),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "打开 GitHub",
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = Color(0x1EFFFFFF))

                    // Releases Updates
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openUrl(AURAVU_RELEASES_URL) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdateAlt,
                                contentDescription = null,
                                tint = config.activeMid,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Releases 版本发布与 APK 更新",
                                    color = Color(0xFFF2F7FC),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "下载最新稳定版 APK，支持直接覆盖升级",
                                    color = Color(0xFF93A5B8),
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "打开 Releases",
                            tint = config.activeMid,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = "版权所有 © 2026 jarod1sun ($AURAVU_AUTHOR_X_HANDLE) · MIT License（不含任何 GPL 组件）。",
                    color = Color(0xFF7D90A4),
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun AboutSectionTitle(title: String, accent: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = title,
            color = Color(0xFFEAF2FA),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun GuideItem(title: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "• $title",
            color = Color(0xFFE6F0FA),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = detail,
            color = Color(0xFFA9B9CA),
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(start = 10.dp)
        )
    }
}
