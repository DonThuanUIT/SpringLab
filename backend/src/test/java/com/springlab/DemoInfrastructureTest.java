package com.springlab;

import java.util.List;
import java.util.UUID;

import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ActiveProfiles("demo")
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:springlab-demo-test;DB_CLOSE_DELAY=-1")
class DemoInfrastructureTest {
    @Autowired
    private TestRestTemplate http;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void servesHealthWithRequestIdAndNoDetails() {
        ResponseEntity<JsonNode> response = http.getForEntity("/actuator/health", JsonNode.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().toString()).isEqualTo("{\"status\":\"UP\"}");

        String requestId = response.getHeaders().getFirst("X-Request-Id");
        assertThat(requestId).isNotBlank();
        assertThat(UUID.fromString(requestId).toString()).isEqualTo(requestId);
    }

    @Test
    void exposesOnlyHealthManagementEndpointAndKeepsPendingCatalogEntriesUnavailable() {
        for (String path : List.of("/actuator", "/actuator/env", "/actuator/beans",
                "/actuator/configprops", "/actuator/metrics", "/h2-console/")) {
            ResponseEntity<String> response = http.getForEntity(path, String.class);
            assertThat(response.getStatusCode()).as(path).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(response.getHeaders().getFirst("X-Request-Id")).as(path).isNotBlank();
        }

        ResponseEntity<JsonNode> catalog = http.getForEntity("/api/v1/labs", JsonNode.class);
        assertThat(catalog.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode labs = catalog.getBody();
        assertThat(labs).isNotNull();
        assertThat(labs.size()).isEqualTo(7);
        assertThat(labs.get(0).path("id").asText()).isEqualTo("M00");
        assertThat(labs.get(0).path("available").asBoolean()).isTrue();
        for (int i = 1; i < labs.size(); i++) {
            assertThat(labs.get(i).path("available").asBoolean())
                    .isEqualTo("P0".equals(labs.get(i).path("priority").asText()));
        }
    }

    @Test
    void startupCommitsTheDeterministicDemoSeed() {
        List<AccountRow> accounts = jdbc.query("select id, label, balance from lab_account order by id",
                (row, index) -> new AccountRow(row.getLong("id"), row.getString("label"), row.getLong("balance")));
        assertThat(accounts).containsExactly(new AccountRow(1, "A", 1_000_000), new AccountRow(2, "B", 1_000_000));

        List<DepartmentRow> departments = jdbc.query("""
                select d.id, count(e.id) as employee_count, min(e.id) as first_employee, max(e.id) as last_employee
                from lab_department d left join lab_employee e on d.id = e.department_id
                group by d.id order by d.id
                """, (row, index) -> new DepartmentRow(row.getLong("id"), row.getLong("employee_count"),
                row.getLong("first_employee"), row.getLong("last_employee")));
        assertThat(departments).hasSize(100);
        for (int i = 0; i < departments.size(); i++) {
            assertThat(departments.get(i)).isEqualTo(new DepartmentRow(i + 1L, 10, i * 10L + 1, i * 10L + 10));
        }
        assertThat(jdbc.queryForObject("select count(*) from lab_employee", Long.class)).isEqualTo(1_000L);
    }

    @Test
    void schemaEnforcesBalanceAndReferenceConstraintsAndIndexesDepartment() {
        assertThatThrownBy(() -> jdbc.update("update lab_account set balance = -1 where id = 1"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "insert into lab_employee (id, name, department_id) values (1001, 'Orphan', 101)"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(jdbc.queryForObject("""
                select count(*) from information_schema.index_columns
                where table_name = 'LAB_EMPLOYEE'
                    and index_name = 'IDX_LAB_EMPLOYEE_DEPARTMENT'
                    and column_name = 'DEPARTMENT_ID'
                """, Long.class)).isEqualTo(1L);
    }

    private record AccountRow(long id, String label, long balance) {
    }

    private record DepartmentRow(long id, long count, long firstEmployee, long lastEmployee) {
    }
}
