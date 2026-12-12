package com.hyperliquid.module

object SideArrivalPolicy {
    fun secondaryTarget(width:Int,height:Int)=width>0 && height>0 && width.toDouble()/height<1.4
    fun promoteToPrimary(incoming:String?,returningSecondary:Boolean)=incoming=="Expanded" ||
        (returningSecondary && incoming in listOf("AppExpanded","BigIsland","SmallIsland","Hidden"))
    fun routeToSmall(primary:String?,incoming:String?,returning:Boolean,userSwipe:Boolean):Boolean {
        if(userSwipe || (primary!="BigIsland" && !(returning && primary=="SmallIsland"))) return false
        return incoming in listOf("Init","Hidden","BigIsland","SmallIsland","ShowOnceBigIsland") ||
            (returning && incoming=="AppExpanded")
    }
}
