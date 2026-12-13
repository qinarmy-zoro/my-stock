package io.zoro.stock.dao;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.springframework.boot.test.context.SpringBootTest.UseMainMethod.ALWAYS;

@SpringBootTest(useMainMethod = ALWAYS)
@Transactional
@Rollback
public class StockDisclosureDaoTests extends DaoTestSupport {

    @Test
    public void queryStartDateForSync(@Autowired StockDisclosureDao dao) {
        dao.queryStartDateForSync(1, LocalDate.now());
    }


}
