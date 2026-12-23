package com.footballintelligence.app.domain

/** Coordinates world systems that must advance together with the career calendar. */
object CareerWeekEngine {
    fun advance(state: AlphaGameState, weeks: Int): AlphaGameState {
        if (state.activeMatch != null) return state
        if (weeks <= 0) return state
        var updated = state
        repeat(weeks) {
            updated = updated.advanceCalendarWeeks(1)
            updated = TrainingEngine.applyWeekly(updated)
            val rivalRound = RivalClubAI.advanceWeek(updated.rivalClubs, updated.cash)
            updated = updated.copy(
                rivalClubs = rivalRound.clubs,
                rivalNews = (rivalRound.news + updated.rivalNews).take(12)
            )
            updated = TransferMarketEngine.refreshMarket(updated)
            if (updated.incomingBids.isNotEmpty()) {
                updated = updated.copy(
                    incomingBids = emptyList(),
                    managerInbox = (listOf("Propostas de transferência não respondidas expiraram ao fim da semana.") + updated.managerInbox).take(30)
                )
            }
            updated = TransferMarketEngine.generateBids(updated)
            updated = MediaSupporterEngine.generate(updated)
            updated = IntegrityEventEngine.generate(updated)
            updated = ManagerCareerEngine.generateOffers(updated)
            updated = ManagerCareerEngine.boardReview(updated).first
        }
        return updated
    }
}
