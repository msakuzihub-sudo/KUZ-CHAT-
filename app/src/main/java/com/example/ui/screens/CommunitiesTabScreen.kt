package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatRowItem
import com.example.data.util.UiState
import com.example.data.util.friendlyTimestamp
import com.example.ui.components.KuzAvatar
import com.example.ui.components.KuzEmptyState
import com.example.ui.components.SectionHeader
import com.example.ui.theme.KuzTheme
import com.example.ui.theme.LocalStrings

@Composable
fun CommunitiesTabScreen(
    chatsState: UiState<List<ChatRowItem>>,
    onOpenChat: (String) -> Unit,
    onCreateGroup: () -> Unit,
) {
    val strings = LocalStrings.current
    val groups = (chatsState as? UiState.Success)?.data
        ?.filter { it.chat.chatType == "group" }
        .orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        item(key = "create_group_card") {
            Surface(
                onClick = onCreateGroup,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("create_group_card"),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GroupAdd,
                            contentDescription = strings.createGroup,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.newGroup,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = strings.communitiesSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (groups.isEmpty()) {
            item(key = "no_groups") {
                KuzEmptyState(
                    title = strings.noGroupsTitle,
                    subtitle = strings.noGroupsSubtitle,
                    iconContent = {
                        Icon(
                            imageVector = Icons.Outlined.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(72.dp),
                        )
                    },
                    actionContent = {
                        Button(onClick = onCreateGroup, shape = RoundedCornerShape(24.dp)) {
                            Icon(Icons.Filled.GroupAdd, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.createGroup)
                        }
                    },
                )
            }
        } else {
            item(key = "groups_hdr") {
                SectionHeader("${strings.yourGroups} (${groups.size})")
            }
            items(groups, key = { it.chat.id }) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenChat(row.chat.id) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KuzAvatar(
                        name = row.displayTitle,
                        colorLong = row.displayAvatarColor,
                        size = 52.dp,
                        isGroup = true,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = row.displayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = friendlyTimestamp(row.chat.lastMessageAt ?: row.chat.createdAt, strings.today, strings.yesterday),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "${row.chat.memberUids.size} ${strings.members} • ${row.chat.lastMessageText.ifBlank { row.chat.description }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(start = 82.dp), color = KuzTheme.colors.divider)
            }
        }
    }
}
