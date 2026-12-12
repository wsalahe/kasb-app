package us.ci.kasb.app.reward

import android.app.Activity

// The one place a rewarded video would plug in.
//
// The rule this file exists to protect: the app never credits anything. A watched video produces a
// transaction id from the network, the app hands that id to our own server, and the server credits
// only when the network's signed server-to-server callback confirms the same id. A client that says
// "I watched it" earns nothing. Duplicate ids are dropped server side.
//
// No adapter is registered today, and that is deliberate: none of the networks whose policies I
// could read allow a reward that converts to cash. Unity LevelPlay's Rewarded Ad Inventory Policy
// (updated 2024-12-04) forbids incentivising an ad view with "real-world rewards such as cash,
// prizes, incentives, gift cards, goods, services, vouchers or anything of value", and Kasb points
// withdraw as cash. Adding a network is a policy question first and a code change second: read the
// current policy, then write an adapter and register it here.
sealed class RewardResult {
    /** The network says the video completed. Only the server may turn this into points. */
    data class Earned(val transactionId: String, val networkId: String) : RewardResult()

    /** Nothing to show right now. The UI must say so plainly and promise nothing. */
    data object NoFill : RewardResult()

    /** The user closed the video before it completed. */
    data object Closed : RewardResult()

    /** The network or the SDK failed. */
    data class Failed(val reason: String) : RewardResult()
}

interface RewardVideoAdapter {
    val networkId: String
    val isReady: Boolean
    suspend fun load(placementId: String)
    fun show(activity: Activity, onResult: (RewardResult) -> Unit)
}

/** Used when no network is configured: it always reports no fill, and it never pretends. */
class NoRewardVideoAdapter : RewardVideoAdapter {
    override val networkId: String = "none"
    override val isReady: Boolean = false
    override suspend fun load(placementId: String) = Unit
    override fun show(activity: Activity, onResult: (RewardResult) -> Unit) = onResult(RewardResult.NoFill)
}

object RewardVideo {
    private val adapters = linkedMapOf<String, RewardVideoAdapter>()

    fun register(adapter: RewardVideoAdapter) {
        adapters[adapter.networkId] = adapter
    }

    fun adapter(networkId: String): RewardVideoAdapter = adapters[networkId] ?: NoRewardVideoAdapter()

    fun configured(): List<String> = adapters.keys.toList()

    fun hasAny(): Boolean = adapters.isNotEmpty()
}
