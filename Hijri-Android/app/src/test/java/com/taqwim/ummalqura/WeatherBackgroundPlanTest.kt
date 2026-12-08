package com.taqwim.ummalqura
import com.taqwim.ummalqura.weather.WeatherBackgroundPlan as Plan
import org.junit.Assert.*
import org.junit.Test
class WeatherBackgroundPlanTest {
    private val correct=Plan.Scheduled(Plan.INTERVAL,Plan.FLEX,true,true)
    @Test fun schedulesWithoutAnyNotificationRequirement() {assertEquals(Plan.Action.REPLACE,Plan.action(true,true,null))}
    @Test fun repeatedResumesKeepExistingWorkInsteadOfPostponingIt() {repeat(10) {assertEquals(Plan.Action.KEEP,Plan.action(true,true,correct))}}
    @Test fun upgradesOldHourlySchedule() {assertEquals(Plan.Action.REPLACE,Plan.action(true,true,correct.copy(interval=3_600_000)))}
    @Test fun turningOffWeatherOrRemovingPositionCancelsWork() {
        assertEquals(Plan.Action.CANCEL,Plan.action(false,true,correct));assertEquals(Plan.Action.CANCEL,Plan.action(true,false,correct))
    }
    @Test fun restoresLostJobAndRepairsNonPersistentOrWrongNetworkJob() {
        for(job in listOf(null,correct.copy(persisted=false),correct.copy(anyNetwork=false),correct.copy(flex=900_000)))
            assertEquals(Plan.Action.REPLACE,Plan.action(true,true,job))
    }
}
