package com.hyperliquid.module

object SideArrivalPolicy {
    fun promoteToPrimary(incoming:String?)=incoming=="Expanded"
    fun routeToSmall(primary:String?,incoming:String?,returning:Boolean,userSwipe:Boolean):Boolean {
        if(userSwipe || (primary!="BigIsland" && !(returning && primary=="SmallIsland"))) return false
        return incoming in listOf("Init","Hidden","BigIsland","SmallIsland","ShowOnceBigIsland") ||
            (returning && incoming=="AppExpanded")
    }
}
