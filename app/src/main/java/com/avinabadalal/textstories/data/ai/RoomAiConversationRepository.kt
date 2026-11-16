package com.avinabadalal.textstories.data.ai

import com.avinabadalal.textstories.data.local.AiMessageDao
import com.avinabadalal.textstories.data.local.AiMessageEntity
import com.avinabadalal.textstories.domain.ai.AiChatKind
import com.avinabadalal.textstories.domain.ai.AiChatMessage
import com.avinabadalal.textstories.domain.ai.AiConversationRepository
import com.avinabadalal.textstories.domain.ai.AiRunInfo
import com.avinabadalal.textstories.domain.ai.AiRuntime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** [AiConversationRepository] that keeps the conversations in the local Room database. */
@Singleton
class RoomAiConversationRepository @Inject constructor(
    private val dao: AiMessageDao,
) : AiConversationRepository {

    override suspend fun load(scriptId: String): List<AiChatMessage> = dao.load(scriptId).map { it.toMessage() }

    override suspend fun save(scriptId: String, message: AiChatMessage) = dao.upsert(message.toEntity(scriptId))

    override suspend fun replace(scriptId: String, messages: List<AiChatMessage>) =
        dao.replaceAll(scriptId, messages.map { it.toEntity(scriptId) })

    override suspend fun clear(scriptId: String) = dao.deleteAll(scriptId)

    private fun AiChatMessage.toEntity(scriptId: String) = AiMessageEntity(
        scriptId = scriptId,
        messageId = id,
        isUser = isUser,
        text = text,
        kind = kind.name,
        optionsJson = strings.encodeToString(options),
        detailsJson = strings.encodeToString(details),
        note = note,
        runRuntime = run?.runtime?.name,
        runModel = run?.model,
        runViaTemplate = run?.viaServerTemplate ?: false,
        inContext = inContext,
    )

    private fun AiMessageEntity.toMessage() = AiChatMessage(
        id = messageId,
        isUser = isUser,
        text = text,
        kind = runCatching { AiChatKind.valueOf(kind) }.getOrDefault(AiChatKind.TEXT),
        options = strings.decodeFromString(optionsJson),
        details = strings.decodeFromString(detailsJson),
        note = note,
        run = runRuntime?.let { runtime ->
            AiRunInfo(
                runtime = runCatching { AiRuntime.valueOf(runtime) }.getOrDefault(AiRuntime.CLOUD),
                model = runModel.orEmpty(),
                viaServerTemplate = runViaTemplate,
            )
        },
        inContext = inContext,
    )

    private companion object {
        val strings = Json
        private val listOfStrings = ListSerializer(String.serializer())

        private fun Json.encodeToString(value: List<String>) = encodeToString(listOfStrings, value)
        private fun Json.decodeFromString(value: String): List<String> = decodeFromString(listOfStrings, value)
    }
}
