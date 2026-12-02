package com.esrrhs.spp.client.spp

import kotlinx.serialization.Serializable
import java.util.UUID

/** 分应用代理模式。 */
@Serializable
enum class PerAppMode {
    /** 代理全部 App（自身仍排除以防环路）。 */
    ALL,

    /** 仅代理选中的 App。 */
    ALLOWED,

    /** 代理除选中之外的 App。 */
    DISALLOWED,
}

/**
 * A standalone server configuration profile.
 *
 * [txBytes]/[rxBytes] track cumulative upload/download bytes across sessions;
 * [pingMs] is the most recent latency check result (-1 if untested).
 */
@Serializable
data class Profile(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val config: SppConfig = SppConfig(),
    val txBytes: Long = 0,
    val rxBytes: Long = 0,
    val perAppMode: PerAppMode = PerAppMode.ALL,
    val perAppPackages: List<String> = emptyList(),
    /** Bypass LAN / private IP ranges. */
    val bypassLan: Boolean = false,
    /** Route user-imported custom IPv4/IPv6 CIDR ranges directly. */
    val bypassCustomCidrs: Boolean = false,
    val pingMs: Int = -1,
) {
    /** 返回首个校验错误码（名称与连接参数）；null 表示合法。 */
    fun validate(): ValidationError? = when {
        name.isBlank() -> ValidationError.NAME_REQUIRED
        perAppMode == PerAppMode.ALLOWED && perAppPackages.isEmpty() ->
            ValidationError.APPS_REQUIRED
        else -> config.validate()
    }
}
