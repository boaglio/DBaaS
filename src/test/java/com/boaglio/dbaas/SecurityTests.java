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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityTests {

    private static final RequestPostProcessor ADMIN = httpBasic("admin", "test-admin");
    private static final RequestPostProcessor USER = httpBasic("user", "test-user");
    private static final String NEW_SQL = "{\"service\":\"s1\",\"method\":\"m1\",\"version\":\"v1\",\"sql\":\"select 42 as answer\"}";
    private static final String QUERY = "{\"service\":\"s1\",\"method\":\"m1\",\"version\":\"v1\"}";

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

    @Test
    void anonymousCanNotUseCatalogOrQueries() throws Exception {
        mvc.perform(get("/api/catalog/all")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/catalog/sql").contentType(MediaType.APPLICATION_JSON).content(NEW_SQL))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/catalog/setup/mysql")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/q").contentType(MediaType.APPLICATION_JSON).content(QUERY))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/mappings")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/q").with(httpBasic("admin", "wrong"))).andExpect(status().isUnauthorized());
    }

    @Test
    void userCanNotChangeCatalog() throws Exception {
        mvc.perform(get("/api/catalog/all").with(USER)).andExpect(status().isForbidden());
        mvc.perform(post("/api/catalog/sql").with(USER).contentType(MediaType.APPLICATION_JSON).content(NEW_SQL))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/catalog/sql").with(USER).contentType(MediaType.APPLICATION_JSON).content(NEW_SQL))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/catalog/sql/1").with(USER)).andExpect(status().isForbidden());
    }

    @Test
    void adminStoresSqlAndUserRunsIt() throws Exception {
        mvc.perform(post("/api/catalog/sql").with(ADMIN).contentType(MediaType.APPLICATION_JSON).content(NEW_SQL))
                .andExpect(status().isOk()).andExpect(content().string("Ok"));
        mvc.perform(get("/api/catalog/all").with(ADMIN)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].service").value("s1"));
        mvc.perform(post("/api/q").with(USER).contentType(MediaType.APPLICATION_JSON).content(QUERY))
                .andExpect(status().isOk()).andExpect(content().string(containsString("42")));
        mvc.perform(delete("/api/catalog/sql/1").with(ADMIN)).andExpect(content().string("Ok"));
    }

    @Test
    void publicPagesStayOpen() throws Exception {
        mvc.perform(get("/index.html")).andExpect(status().isOk());
        mvc.perform(get("/webjars/bootstrap/4.5.2/css/bootstrap.min.css")).andExpect(status().isOk());
        mvc.perform(get("/actuator/info")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components").doesNotExist());
        mvc.perform(get("/actuator/health").with(USER)).andExpect(jsonPath("$.components").exists());
    }

}
