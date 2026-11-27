package ua.edu.nuos.termwork7;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import ua.edu.nuos.termwork7.entity.SelectionStatus;
import ua.edu.nuos.termwork7.entity.Work;
import ua.edu.nuos.termwork7.repository.SelectionRepository;
import ua.edu.nuos.termwork7.repository.WorkRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Перевіряє, що тестові дані з db/data.sql читаються через сутності й не порушують правил розподілу.
 */
@SpringBootTest
@Import(TestSchemaConfig.class)
class DataSqlTests {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WorkRepository workRepository;

    @Autowired
    private SelectionRepository selectionRepository;

    @Test
    @Transactional
    void entitiesReadTestData() {
        List<Work> works = workRepository.findByPeriodId(1L);
        assertThat(works).isNotEmpty();
        assertThat(works.get(0).getStudent().getUser().getLastName()).isNotBlank();
        assertThat(selectionRepository.findByPeriodIdAndStatusOrderByCreatedAtAsc(1L, SelectionStatus.PENDING)).isNotEmpty();
    }

    @Test
    void oneHeadmanPerGroup() {
        Integer bad = jdbc.queryForObject(
                "select count(*) from (select group_id from students where is_headman group by group_id having count(*) <> 1) x",
                Integer.class);
        assertThat(bad).isZero();
    }

    @Test
    void onePendingSelectionPerStudentInPeriod() {
        Integer bad = jdbc.queryForObject(
                "select count(*) from (select period_id, student_id from selections where status = 'PENDING' "
                        + "group by period_id, student_id having count(*) > 1) x",
                Integer.class);
        assertThat(bad).isZero();
    }

    @Test
    void worksDoNotExceedQuota() {
        Integer bad = jdbc.queryForObject(
                "select count(*) from (select w.period_id, w.teacher_id, count(*) c from works w "
                        + "group by w.period_id, w.teacher_id) x "
                        + "left join teacher_quotas q on q.period_id = x.period_id and q.teacher_id = x.teacher_id "
                        + "where q.max_students is null or x.c > q.max_students",
                Integer.class);
        assertThat(bad).isZero();
    }

    @Test
    void oneOpenQualificationPeriodPerGroup() {
        Integer bad = jdbc.queryForObject(
                "select count(*) from (select group_id from distribution_periods "
                        + "where status = 'OPEN' and work_type = 'QUALIFICATION' group by group_id having count(*) > 1) x",
                Integer.class);
        assertThat(bad).isZero();
    }
}
