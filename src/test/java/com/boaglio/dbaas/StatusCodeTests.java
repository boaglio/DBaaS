package com.boaglio.dbaas;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Regression tests for issue #1: services must answer with 200 on success,
 * 404 when no rows or target resource is found, 400 when a required ID is missing,
 * and 500 on execution errors.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StatusCodeTests {

    private static final RequestPostProcessor ADMIN = httpBasic("admin", "test-admin");
    private static final RequestPostProcessor USER = httpBasic("user", "test-user");

    private static final String SQL_WITH_ROWS = "{\"service\":\"s1\",\"method\":\"m1\",\"version\":\"v1\",\"sql\":\"select 42 as answer\"}";
    private static final String SQL_WITHOUT_ROWS = "{\"service\":\"s1\",\"method\":\"empty\",\"version\":\"v1\",\"sql\":\"select 1 as answer where 1 = 0\"}";
    private static final String SQL_WITH_ERROR = "{\"service\":\"s1\",\"method\":\"broken\",\"version\":\"v1\",\"sql\":\"select * from table_that_does_not_exist\"}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void emptyCatalog() {
        jdbcTemplate.execute("drop table if exists dbaas_catalog");
        jdbcTemplate.execute("create table dbaas_catalog (id bigint not null auto_increment primary key,"
                + "service varchar(100), method varchar(100), version varchar(30), full_sql varchar(16000),"
                + "created timestamp, updated timestamp)");
    }

    private static String query(String method) {
        return "{\"service\":\"s1\",\"method\":\"" + method + "\",\"version\":\"v1\"}";
    }

    private void store(String sql) throws Exception {
        mvc.perform(post("/api/catalog/sql").with(ADMIN).contentType(MediaType.APPLICATION_JSON).content(sql))
                .andExpect(status().isOk()).andExpect(content().string("Ok"));
    }

    @Test
    void emptyCatalogReturnsNotFound() throws Exception {
        mvc.perform(get("/api/catalog/all").with(ADMIN)).andExpect(status().isNotFound())
                .andExpect(content().string(""));
        mvc.perform(get("/api/catalog/q/sample").with(ADMIN)).andExpect(status().isNotFound())
                .andExpect(content().string(""));
    }

    @Test
    void catalogSearchReturnsOkOnlyWhenItHasData() throws Exception {
        store(SQL_WITH_ROWS);

        mvc.perform(get("/api/catalog/q/m1").with(ADMIN)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].method").value("m1"));
        mvc.perform(get("/api/catalog/q/does-not-exist").with(ADMIN)).andExpect(status().isNotFound());
    }

    @Test
    void catalogWritesReturnOkOnSuccess() throws Exception {
        store(SQL_WITH_ROWS);

        mvc.perform(put("/api/catalog/sql").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":1,\"service\":\"s1\",\"method\":\"m1\",\"version\":\"v2\",\"sql\":\"select 7 as answer\"}"))
                .andExpect(status().isOk()).andExpect(content().string("Ok"));
        mvc.perform(get("/api/catalog/all").with(ADMIN)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].version").value("v2"));

        mvc.perform(delete("/api/catalog/sql/1").with(ADMIN)).andExpect(status().isOk())
                .andExpect(content().string("Ok"));
        mvc.perform(get("/api/catalog/all").with(ADMIN)).andExpect(status().isNotFound());
    }

    @Test
    void catalogWritesReturnClientErrorOnInvalidId() throws Exception {
        mvc.perform(put("/api/catalog/sql").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":999,\"service\":\"s1\",\"method\":\"m1\",\"version\":\"v1\",\"sql\":\"select 1\"}"))
                .andExpect(status().isNotFound()).andExpect(content().string("Invalid ID"));
        mvc.perform(delete("/api/catalog/sql/999").with(ADMIN)).andExpect(status().isNotFound())
                .andExpect(content().string("Invalid ID"));
        mvc.perform(put("/api/catalog/sql").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"service\":\"s1\",\"method\":\"m1\",\"version\":\"v1\",\"sql\":\"select 1\"}"))
                .andExpect(status().isBadRequest()).andExpect(content().string("Invalid ID"));
    }

    @Test
    void queryWithRowsReturnsOk() throws Exception {
        store(SQL_WITH_ROWS);

        mvc.perform(post("/api/q").with(USER).contentType(MediaType.APPLICATION_JSON).content(query("m1")))
                .andExpect(status().isOk()).andExpect(content().string(containsString("42")));
    }

    @Test
    void queryWithoutRowsReturnsNotFound() throws Exception {
        store(SQL_WITHOUT_ROWS);

        mvc.perform(post("/api/q").with(USER).contentType(MediaType.APPLICATION_JSON).content(query("empty")))
                .andExpect(status().isNotFound()).andExpect(content().string(""));
    }

    @Test
    void unknownQueryReturnsNotFound() throws Exception {
        mvc.perform(post("/api/q").with(USER).contentType(MediaType.APPLICATION_JSON).content(query("missing")))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("\"exception\":\"Query not found\"")));
    }

    @Test
    void queryWithInvalidSqlReturnsServerError() throws Exception {
        store(SQL_WITH_ERROR);

        mvc.perform(post("/api/q").with(USER).contentType(MediaType.APPLICATION_JSON).content(query("broken")))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(containsString("\"exception\":\"Query error\"")));
    }

    @Test
    void queryWithWrongParametersReturnsServerError() throws Exception {
        store("{\"service\":\"s1\",\"method\":\"by-id\",\"version\":\"v1\",\"sql\":\"select ? as answer\"}");

        mvc.perform(post("/api/q").with(USER).contentType(MediaType.APPLICATION_JSON)
                .content("{\"service\":\"s1\",\"method\":\"by-id\",\"version\":\"v1\",\"params\":[1,2]}"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(containsString("\"exception\":")));
    }

    @Test
    void mockServicesStillReturnOk() throws Exception {
        mvc.perform(get("/api/host")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.not("")));
        mvc.perform(get("/api/time")).andExpect(status().isOk());
    }
}
