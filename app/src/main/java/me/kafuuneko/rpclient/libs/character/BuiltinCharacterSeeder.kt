package me.kafuuneko.rpclient.libs.character

import android.content.Context
import com.google.gson.Gson
import me.kafuuneko.rpclient.libs.AppModel
import me.kafuuneko.rpclient.libs.room.entity.Character
import me.kafuuneko.rpclient.libs.room.repository.CharacterRepository
import me.kafuuneko.rpclient.libs.room.repository.FileRepository
import org.json.JSONArray

private const val ASSET_DIR = "builtin_characters"

/** 首次启动时写入内置角色；用户删除后不会再次添加。 */
class BuiltinCharacterSeeder(
    private val mContext: Context,
    private val mCharacters: CharacterRepository,
    private val mFiles: FileRepository,
    private val mGson: Gson,
) {
    /** 按资源清单创建角色，完成后记录标记。 */
    suspend fun seed() {
        if (AppModel.builtinCharactersSeeded) return
        val json = mContext.assets.open("$ASSET_DIR/characters.json")
            .bufferedReader()
            .use { it.readText() }
        val items = JSONArray(json)
        val existingNames = mCharacters.getAllCharacters().mapTo(mutableSetOf()) { it.name }
        // 倒序写入，使列表顺序与清单一致。
        for (index in items.length() - 1 downTo 0) {
            val item = items.getJSONObject(index)
            val name = item.getString("name")
            if (name in existingNames) continue
            val bytes = mContext.assets.open("$ASSET_DIR/${item.getString("avatar")}")
                .use { it.readBytes() }
            val tags = item.getJSONArray("tags")
            mCharacters.saveCharacter(
                Character(
                    name = name,
                    avatar = mFiles.saveFile(bytes, "image/png"),
                    characterTags = mGson.toJson(List(tags.length()) { tags.getString(it) }),
                    description = item.getString("description"),
                    creatorNotes = item.getString("tagline"),
                    personality = item.getString("personality"),
                    scenario = item.getString("scenario"),
                    firstMessages = item.getString("firstMessage"),
                    examplesOfDialogue = "",
                    postHistoryInstructions = "",
                    creator = "Rain AI",
                ),
            )
        }
        AppModel.builtinCharactersSeeded = true
    }
}
