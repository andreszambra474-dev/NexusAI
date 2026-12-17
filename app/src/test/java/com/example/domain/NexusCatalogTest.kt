package com.example.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexusCatalogTest {

    @Test
    fun toolsCatalog_containsMoreThan15DistinctTools() {
        val tools = NexusToolsCatalog.allTools
        assertTrue("Expected > 15 tools, got ${tools.size}", tools.size > 15)
        assertEquals(tools.size, tools.map { it.id }.toSet().size)
    }

    @Test
    fun plans_matchExactRequestedPrices() {
        assertEquals("$11.99", PlanTier.SPARK.priceDisplay)
        assertEquals("Plan Spark", PlanTier.SPARK.title)
        assertEquals("$19.99", PlanTier.PRO.priceDisplay)
        assertEquals("Plan Pro", PlanTier.PRO.title)
        assertEquals(2, PlanTier.entries.count { it != PlanTier.FREE })
    }

    @Test
    fun agentRoles_includeAllSpecialists() {
        assertEquals(5, AgentRole.entries.size)
        assertEquals(AgentRole.VIDEO_DIRECTOR, AgentRole.fromId("video_director"))
    }
}
