package com.example.fivecardsrummy.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AgentHistoryRequest(
    @SerialName("p_device_id") val deviceId: String,
    @SerialName("p_limit") val limit: Int = 30
)

@Serializable
data class SaveAgentMessageRequest(
    @SerialName("p_device_id") val deviceId: String,
    @SerialName("p_role") val role: String,
    @SerialName("p_content") val content: String,
    @SerialName("p_action_tag") val actionTag: String? = null,
    @SerialName("p_created_at_millis") val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class UpdateAgentPreferencesRequest(
    @SerialName("p_device_id") val deviceId: String,
    @SerialName("p_voice_wake_enabled") val voiceWakeEnabled: Boolean,
    @SerialName("p_auto_speak_enabled") val autoSpeakEnabled: Boolean
)

@Serializable
data class AgentMessageDto(
    @SerialName("id") val id: String = "",
    @SerialName("role") val role: String = "assistant",
    @SerialName("content") val content: String = "",
    @SerialName("action_tag") val actionTag: String? = null,
    @SerialName("created_at_millis") val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class AgentProfileAndHistoryResponse(
    @SerialName("device_id") val deviceId: String = "",
    @SerialName("agent_name") val agentName: String = "Nihal",
    @SerialName("voice_wake_enabled") val voiceWakeEnabled: Boolean = true,
    @SerialName("auto_speak_enabled") val autoSpeakEnabled: Boolean = true,
    @SerialName("messages") val messages: List<AgentMessageDto> = emptyList()
)

@Serializable
data class AgentClearResponse(
    @SerialName("cleared") val cleared: Boolean = true
)
