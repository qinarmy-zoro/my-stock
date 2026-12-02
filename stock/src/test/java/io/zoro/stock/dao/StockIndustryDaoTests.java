package io.zoro.stock.dao;

import io.zoro.stock.domain.StockIndustry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/// Integration tests for {@link StockIndustryDao}.
public class StockIndustryDaoTests extends AbstractDaoTests {

    @Test
    public void saveIndustry(@Autowired StockIndustryDao dao) {
        final StockIndustry industry;
        industry = newIndustry(uniqueCode());
        dao.saveIndustry(industry);
        assertTrue(industry.id > 0L, "saveIndustry must generate a Snowflake id");
    }

    @Test
    public void queryAllIndustries(@Autowired StockIndustryDao dao) {
        final StockIndustry industry;
        industry = newIndustry(uniqueCode());
        dao.saveIndustry(industry);
        final List<StockIndustry> industries;
        industries = dao.queryAllIndustries();
        final boolean found;
        found = industries.stream().anyMatch(item -> item.id == industry.id);
        assertTrue(found, "queryAllIndustries must contain the inserted industry");
    }

    private static StockIndustry newIndustry(String code) {
        final StockIndustry industry;
        industry = new StockIndustry();
        industry.name = "dao-test-" + code;
        industry.source = "TEST";
        return industry;
    }

}
