package me.kafuuneko.rpclient.feature.main.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.kafuuneko.rpclient.R
import me.kafuuneko.rpclient.feature.main.model.items.MainRecentCharacterItem
import me.kafuuneko.rpclient.feature.main.presentation.MainHomeRecentState
import me.kafuuneko.rpclient.feature.main.presentation.MainUiIntent
import me.kafuuneko.rpclient.model.HomeRecentMode
import me.kafuuneko.rpclient.ui.widgets.RpInfoCard

/** 最近区域的标题同时作为下拉入口；是否展开只是当前控件的临时状态。 */
@Composable
internal fun RecentModeSelector(
    mode: HomeRecentMode,
    enabled: Boolean,
    onSelect: (HomeRecentMode) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        // 仅标题区域响应点击，多选期间保留原来的标题展示。
        Row(
            modifier = Modifier
                .clickable(enabled = enabled, role = Role.DropdownList) { expanded = true }
                .defaultMinSize(minHeight = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(mode.titleRes()),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (enabled) {
                Icon(imageVector = Icons.Rounded.KeyboardArrowDown, contentDescription = null)
            }
        }
        // 选择后先收起菜单，再交给 ViewModel 刷新并保存模式。
        DropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            HomeRecentMode.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.titleRes())) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

@StringRes
private fun HomeRecentMode.titleRes(): Int = when (this) {
    HomeRecentMode.RecentContent -> R.string.recent_content
    HomeRecentMode.RecentCharacters -> R.string.home_recent_characters
}

private const val CHARACTER_COLUMNS = 2

/** 网格行以首个角色作为稳定键。 */
private fun recentCharacterRowKey(row: List<MainRecentCharacterItem>) =
    "character-row-${row.first().characterId}"

/** 依据首页列表的真实可见范围请求头像，资源入口和屏外角色不参与解码。 */
@Composable
internal fun RecentAvatarViewport(
    listState: LazyListState,
    characters: List<MainRecentCharacterItem>,
    emit: MainUiIntent.() -> Unit,
) {
    // 大图卡片约占半个屏幕宽度，解码尺寸随之确定。
    val sizePx = with(LocalDensity.current) {
        (LocalConfiguration.current.screenWidthDp.dp / CHARACTER_COLUMNS).roundToPx()
    }
    // 视口计算只处理列表键，不在 Compose 中读取或解码文件。
    LaunchedEffect(listState, characters, sizePx) {
        val avatarsByKey = characters.chunked(CHARACTER_COLUMNS).associate { row ->
            recentCharacterRowKey(row) to row.map { it.avatarUuid }.filter(String::isNotBlank)
        }
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo
                .flatMapTo(mutableSetOf()) { avatarsByKey[it.key].orEmpty() }
        }.collect { uuids ->
            MainUiIntent.VisibleRecentAvatarsChanged(
                avatarUuids = uuids,
                sizePx = sizePx
            ).emit()
        }
    }
}

/** 首页只负责渲染角色入口，不持有角色详情页的筛选或会话状态。 */
internal fun LazyListScope.recentCharacterItems(
    state: MainHomeRecentState.RecentCharacters,
    emit: MainUiIntent.() -> Unit,
) {
    // 角色库可能非空，但还没有角色参加任何内容。
    if (state.characters.isEmpty()) {
        item {
            RpInfoCard(
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.Person,
                title = stringResource(R.string.home_recent_characters),
                subtitle = stringResource(R.string.home_recent_characters_empty),
            )
        }
        return
    }
    items(
        items = state.characters.chunked(CHARACTER_COLUMNS),
        key = ::recentCharacterRowKey,
    ) { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { character ->
                CharacterPortraitCard(
                    modifier = Modifier.weight(1f),
                    character = character,
                    avatar = state.avatars[character.avatarUuid],
                    onClick = {
                        MainUiIntent.OpenCharacterContent(character.characterId).emit()
                    },
                )
            }
            repeat(CHARACTER_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** 竖版角色大图卡片，文字叠放在底部渐变上。 */
@Composable
private fun CharacterPortraitCard(
    modifier: Modifier,
    character: MainRecentCharacterItem,
    avatar: ImageBitmap?,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        if (avatar != null) {
            Image(
                bitmap = avatar,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(64.dp)
                    .align(Alignment.Center),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                    ),
                )
                .padding(start = 12.dp, end = 12.dp, top = 32.dp, bottom = 12.dp),
        ) {
            Text(
                text = character.characterName.ifBlank {
                    stringResource(R.string.unknown_character)
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = character.latestTitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
