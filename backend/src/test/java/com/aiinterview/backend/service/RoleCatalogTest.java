package com.aiinterview.backend.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RoleCatalogTest {
    private final RoleCatalog catalog = new RoleCatalog();

    @Test
    void checksContextualRoleSkillsUsingAliasesAndWholeWords() {
        var result = catalog.match("Microsoft", "Data Scientist", "Used pandas and PostgreSQL for a forecasting project.");
        assertEquals(2, result.found());
        assertEquals(4, result.total());
        assertEquals(50, result.coveragePercent());
        assertEquals("partial", result.suitability());
        assertTrue(result.missing().contains("Machine learning"));
        assertTrue(result.evidence().getFirst().excerpt().contains("pandas"));
        var frontend = catalog.match("Salesforce", "Frontend Engineer", "A Java developer used reactive streams.");
        assertEquals(0, frontend.found());
        assertEquals("limited", frontend.suitability());
        assertEquals("strong", catalog.match("Microsoft", "Data Scientist",
                "Used pandas, PostgreSQL, statistical analysis, and scikit-learn.").suitability());
    }

    @Test
    void rejectsAnUnrelatedCompanyAndRolePair() {
        assertThrows(IllegalArgumentException.class, () -> catalog.requireRole("Amazon", "TCS Ninja"));
        assertThrows(IllegalArgumentException.class, () -> catalog.match("Amazon", "Data Engineer", " "));
    }
}
