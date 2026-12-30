package me.kafuuneko.rpclient.feature.main.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import me.kafuuneko.rpclient.feature.main.presentation.MainHomeState
import me.kafuuneko.rpclient.feature.main.presentation.MainUiIntent
import me.kafuuneko.rpclient.model.HomeRecentMode
import me.kafuuneko.rpclient.ui.widgets.PageFilterChip as FilterChip
import me.kafuuneko.rpclient.ui.widgets.RpInfoCard
import me.kafuuneko.rpclient.ui.widgets.RpLazyColumn
import me.kafuuneko.rpclient.utils.formatTimestamp

private const val CHARACTER_COLUMNS = 2

/** 列表行以首个角色作为稳定键。 */
private fun recentCharacterRowKey(row: List<MainRecentCharacterItem>) =
    "character-row-${row.first().characterId}"

/** 依据列表的真实可见范围请求头像，屏外角色不参与解码。 */
@Composable
internal fun RecentAvatarViewport(
    listState: LazyListState,
    rows: List<List<MainRecentCharacterItem>>,
    emit: MainUiIntent.() -> Unit,
) {
    val sizePx = with(LocalDensity.current) {
        (LocalConfiguration.current.screenWidthDp.dp / CHARACTER_COLUMNS).roundToPx()
    }
    LaunchedEffect(listState, rows, sizePx) {
        val avatarsByKey = rows.associate { row ->
            recentCharacterRowKey(row) to row.map { it.avatarUuid }.filter(String::isNotBlank)
        }
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo
                .flatMapTo(mutableSetOf()) { avatarsByKey[it.key].orEmpty() }
        }.collect { uuids ->
            MainUiIntent.VisibleRecentAvatarsChanged(avatarUuids = uuids, sizePx = sizePx).emit()
        }
    }
}

private enum class HomeCategory(val labelRes: Int, val tag: String?) {
    ForYou(R.string.category_for_you, null),
    Female(R.string.category_female, "Perempuan"),
    Male(R.string.category_male, "Laki-laki"),
}

/** 首页：分类标签与双列角色大图。 */
@Composable
internal fun MainCharacterHomePage(
    state: MainHomeState,
    emit: MainUiIntent.() -> Unit,
) {
    val recent = state.recentState as? MainHomeRecentState.RecentCharacters ?: return
    var category by rememberSaveable { mutableStateOf(HomeCategory.ForYou) }
    val rows = remember(recent.characters, category) {
        recent.characters
            .filter { item -> category.tag?.let { item.tags.contains("\"$it\"") } ?: true }
            .chunked(CHARACTER_COLUMNS)
    }
    val listState = rememberLazyListState()
    RecentAvatarViewport(listState = listState, rows = rows, emit = emit)
    RpLazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(Modifier.statusBarsPadding().padding(horizontal = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Rain AI",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { MainUiIntent.OpenContentSearch.emit() }) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.content_search_title),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeCategory.entries.forEach { option ->
                        FilterChip(
                            selected = category == option,
                            onClick = { category = option },
                            label = { Text(stringResource(option.labelRes)) },
                        )
                    }
                }
            }
        }
        items(items = rows, key = ::recentCharacterRowKey) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { character ->
                    CharacterPortraitCard(
                        modifier = Modifier.weight(1f),
                        character = character,
                        avatar = recent.avatars[character.avatarUuid],
                        onClick = {
                            MainUiIntent.OpenCharacterContent(character.characterId).emit()
                        },
                    )
                }
                repeat(CHARACTER_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 聊天页的角色行：圆形头像、名称、最近标题与时间。 */
internal fun LazyListScope.chatRowItems(
    characters: List<MainRecentCharacterItem>,
    state: MainHomeRecentState.RecentCharacters,
    emit: MainUiIntent.() -> Unit,
) {
    if (characters.isEmpty()) {
        item {
            RpInfoCard(
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.Person,
                title = stringResource(R.string.no_recent_chats),
                subtitle = stringResource(R.string.no_recent_chats_desc),
            )
        }
        return
    }
    items(items = characters, key = { recentCharacterRowKey(listOf(it)) }) { character ->
        Column(
            Modifier.clickable {
                MainUiIntent.OpenCharacterContent(character.characterId).emit()
            },
        ) {
            Row(
                modifier = Modifier.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    val avatar = state.avatars[character.avatarUuid]
                    if (avatar != null) {
                        Image(
                            bitmap = avatar,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(imageVector = Icons.Rounded.Person, contentDescription = null)
                    }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp),
                ) {
                    Text(
                        text = character.characterName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = character.latestTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = character.latestTime.formatTimestamp("MM-dd HH:mm"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** 聊天页标题与“角色 / 全部”切换。 */
@Composable
internal fun ChatsHeader(
    mode: HomeRecentMode,
    emit: MainUiIntent.() -> Unit,
) {
    Column(Modifier.padding(top = 12.dp)) {
        Text(
            text = stringResource(R.string.nav_chats),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == HomeRecentMode.RecentCharacters,
                onClick = {
                    MainUiIntent.SelectRecentMode(HomeRecentMode.RecentCharacters).emit()
                },
                label = { Text(stringResource(R.string.character)) },
            )
            FilterChip(
                selected = mode == HomeRecentMode.RecentContent,
                onClick = { MainUiIntent.SelectRecentMode(HomeRecentMode.RecentContent).emit() },
                label = { Text(stringResource(R.string.home_session_filter_all)) },
            )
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
                text = character.description,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
