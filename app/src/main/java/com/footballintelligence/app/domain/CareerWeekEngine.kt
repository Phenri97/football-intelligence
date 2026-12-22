package com.footballintelligence.app.domain

/** Coordinates world systems that must advance together with the career calendar. */
object CareerWeekEngine {
    fun advance(state: AlphaGameState, weeks: Int): AlphaGameState {
        if (weeks <= 0) return state
        var updated = state.advanceCalendarWeeks(weeks)
        repeat(weeks) {
            val rivalRound = RivalClubAI.advanceWeek(updated.rivalClubs, updated.cash)
            updated = updated.copy(
                rivalClubs = rivalRound.clubs,
                rivalNews = (rivalRound.news + updated.rivalNews).take(12)
            )
            updated = TransferMarketEngine.generateBids(updated)
            updated = MediaSupporterEngine.generate(updated)
            updated = IntegrityEventEngine.generate(updated)
            updated = ManagerCareerEngine.generateOffers(updated)
            updated = ManagerCareerEngine.boardReview(updated).first
        }
        return updated
    }
}
