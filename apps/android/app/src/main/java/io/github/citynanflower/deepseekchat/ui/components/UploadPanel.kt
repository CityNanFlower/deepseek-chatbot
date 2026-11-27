package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.foundation.layout.width
import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import io.github.citynanflower.deepseekchat.R
import io.github.citynanflower.deepseekchat.ui.ChatViewModel
import io.github.citynanflower.deepseekchat.ui.DraftAttachment
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.ui.LocalIsDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 相册照片（MediaStore 最新 20 张，官方上传面板同款） */
data class GalleryPhoto(val id: Long, val uri: Uri)

/** 权限态：0=未授权 1=部分授权(API34+ 用户选图) 2=完全授权 */
private fun galleryPermission(context: Context): Int {
    fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    return when {
        Build.VERSION.SDK_INT >= 34 -> when {
            granted(Manifest.permission.READ_MEDIA_IMAGES) -> 2
            granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> 1
            else -> 0
        }
        Build.VERSION.SDK_INT >= 33 -> if (granted(Manifest.permission.READ_MEDIA_IMAGES)) 2 else 0
        else -> if (granted(Manifest.permission.READ_EXTERNAL_STORAGE)) 2 else 0
    }
}

private fun galleryPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

/** 官方 pm8：date_added DESC, _id DESC；完全授权 limit 20，部分授权加载全部已选 */
private fun loadGalleryPhotos(context: Context, partial: Boolean): List<GalleryPhoto> {
    val out = ArrayList<GalleryPhoto>()
    runCatching {
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID),
            null,
            null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC, ${MediaStore.Images.Media._ID} DESC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (cursor.moveToNext() && (partial || out.size < 20)) {
                val id = cursor.getLong(idCol)
                out.add(
                    GalleryPhoto(
                        id,
                        ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id),
                    ),
                )
            }
        }
    }
    return out
}

/**
 * 官方上传面板（UploadPanel.kt 同款，内联在输入卡内）：
 * 照片横排(80dp/圆角16/最新20张) + 拍照/相册/文件三块(#F5F5F5/圆角16/min84) + 底部提示占位(min40)。
 * 未授权时照片行不渲染（官方行为）；部分授权行尾追加「授权更多可访问图片」块。
 */
@Composable
fun UploadPanel(
    attachments: List<DraftAttachment>,
    vm: ChatViewModel,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onFiles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDark.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var permission by remember { mutableIntStateOf(galleryPermission(context)) }
    var photos by remember { mutableStateOf<List<GalleryPhoto>>(emptyList()) }

    fun reload() {
        permission = galleryPermission(context)
        if (permission == 0) {
            photos = emptyList()
            return
        }
        scope.launch(Dispatchers.IO) {
            val list = loadGalleryPhotos(context, permission == 1)
            withContext(Dispatchers.Main) { photos = list }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { reload() }

    LaunchedEffect(Unit) {
        if (permission == 0) permLauncher.launch(galleryPermissions()) else reload()
    }

    Column(modifier.fillMaxWidth()) {
        if (photos.isNotEmpty() || permission == 1) {
            LazyRow(
                Modifier
                    // 官方实测：卡片底→缩略图 7.6dp，缩略图 76dp，屏幕左右 19dp
                    // （Composer 根已有 12dp 外距，这里再让 8dp）
                    .padding(top = 8.dp)
                    .height(76.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(photos, key = { it.id }) { photo ->
                    val attachmentId = vm.galleryAttachmentId(photo.id)
                    val selected = attachmentId != null && attachments.any { it.file.id == attachmentId }
                    PhotoTile(
                        photo = photo,
                        selected = selected,
                        onClick = {
                            if (selected) vm.removeGalleryPhoto(photo.id)
                            else vm.addGalleryPhoto(photo.uri, photo.id)
                        },
                    )
                }
                if (permission == 1) {
                    item(key = "add-more") {
                        AddMoreTile(onClick = { permLauncher.launch(galleryPermissions()) })
                    }
                }
            }
        }
        // 三块：拍照 → 相册 → 文件（官方顺序），三等宽、间距 8dp
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 三块固定 96dp、整体水平居中（宽屏不散开）
            ActionBlock(io.github.citynanflower.deepseekchat.ui.i18n.tr("拍照"), DsIcons.offCamera, 22.dp, onCamera, Modifier.width(96.dp))
            ActionBlock(io.github.citynanflower.deepseekchat.ui.i18n.tr("相册"), DsIcons.offAlbum, 20.dp, onGallery, Modifier.width(96.dp))
            ActionBlock(io.github.citynanflower.deepseekchat.ui.i18n.tr("文件"), DsIcons.offPaperclip20, 22.dp, onFiles, Modifier.width(96.dp))
        }
        // 官方面板底部留白：tile 底→屏幕底 71.6dp（Scaffold 已含 24dp 导航条，这里 48dp）
        Box(Modifier.fillMaxWidth().height(48.dp))
    }
}

/** 照片缩略图：76dp/圆角16/1dp 描边；选中=暗遮罩+右上白底黑勾圆标（官方 gpb 同款） */
@Composable
private fun PhotoTile(photo: GalleryPhoto, selected: Boolean, onClick: () -> Unit) {
    val isDark = LocalIsDark.current
    val overlay by animateColorAsState(
        targetValue = when {
            !selected -> Color.Transparent
            isDark -> Color(0x99000000)
            else -> Color(0x3D000000)
        },
        animationSpec = spring(stiffness = 3800f, dampingRatio = 1f),
        label = "photoOverlay",
    )
    Box(
        Modifier
            .size(76.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark) Color(0xFF333333) else Color(0xFFF5F5F5))
            .border(
                1.dp,
                if (isDark) Color(0x29FFFFFF) else Color(0x14000000),
                RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = photo.uri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(76.dp),
        )
        Box(Modifier.size(76.dp).background(overlay))
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-6).dp, y = 6.dp)
                .size(20.dp)
                .shadow(4.dp, CircleShape, ambientColor = Color(0x28000000), spotColor = Color(0x28000000))
                .clip(CircleShape)
                .background(if (selected) Color.White else Color(0x66000000))
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_checked_filled_16),
                    contentDescription = null,
                    tint = Color(0xFF0F0F0F),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

/** 部分授权行尾块：76dp 方块 + 18dp 加号 + 「授权更多可访问图片」（官方 y77 同款） */
@Composable
private fun AddMoreTile(onClick: () -> Unit) {
    val isDark = LocalIsDark.current
    Box(
        Modifier
            .size(76.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark) Color(0xFF333333) else Color(0xFFF5F5F5))
            .clickable(onClick = onClick),
    ) {
        Column(
            Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            Icon(
                painter = DsIcons.offPlus20,
                contentDescription = null,
                tint = if (isDark) Color(0xFFB9BABB) else Color(0xFF7D7F85),
                modifier = Modifier.size(18.dp),
            )
            Text(
                io.github.citynanflower.deepseekchat.ui.i18n.tr("授权更多可访问图片"),
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = if (isDark) Color(0xFFE5E5E5) else Color(0xFF545557),
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 选项块：高 80dp（官方实测 2002..2212px）/圆角16/#F5F5F5(深#3C3C3D)，图标+fs15 W500 文字纵排居中 */
@Composable
private fun ActionBlock(
    label: String,
    icon: Painter,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDark.current
    val scale = LocalFontScale.current
    val fg = if (isDark) Color(0xFFF8F8F8) else Color(0xFF0F0F0F)
    Column(
        modifier
            .height(80.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark) Color(0xFF3C3C3D) else Color(0xFFF5F5F5))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(iconSize))
        Text(
            label,
            fontSize = (15 * scale).sp,
            lineHeight = (22 * scale).sp,
            letterSpacing = (0.15 * scale).sp,
            fontWeight = FontWeight.Medium,
            color = fg,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}