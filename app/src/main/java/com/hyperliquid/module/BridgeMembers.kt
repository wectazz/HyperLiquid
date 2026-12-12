package com.hyperliquid.module

/** Bind a scene to native content identities, never to the number/order of window roots. */
data class BridgeMembers(val main:Int,val side:Int) {
    operator fun contains(identity:Int)=identity==main || identity==side
    companion object {
        fun select(before:Map<Int,String>,after:Map<Int,String>,merging:Set<Int>):BridgeMembers? {
            val main=after.entries.firstOrNull {it.value=="BigIsland"}?.key ?: return null
            val oldSmall=before.entries.firstOrNull {it.value=="SmallIsland" && it.key!=main}?.key
            val newSmall=after.entries.firstOrNull {it.value=="SmallIsland" && it.key!=main}?.key
            val side=oldSmall?.takeIf {it in merging} ?: newSmall ?: oldSmall ?: return null
            return BridgeMembers(main,side)
        }
    }
}
