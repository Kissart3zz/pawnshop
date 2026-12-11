package com.example.pawnshop;

import com.example.pawnshop.model.*;
import com.example.pawnshop.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WebTests {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PledgeRepository pledges;
    @Autowired PasswordEncoder encoder;

    @BeforeEach void users() {
        for (Role role : Role.values()) {
            User user = new User(); user.setUsername(role.name()); user.setRole(role);
            user.setPassword(encoder.encode("test-password")); users.save(user);
        }
    }

    @Test void apiAndDocsRoleMatrix() throws Exception {
        mvc.perform(get("/api/pledges")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/pledges").with(httpBasic("EMPLOYEE", "wrong"))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/pledges").with(httpBasic("USER", "test-password"))).andExpect(status().isForbidden());
        for (String role : new String[]{"EMPLOYEE", "ADMIN"}) {
            mvc.perform(get("/api/pledges").with(httpBasic(role, "test-password"))).andExpect(status().isOk()).andExpect(content().json("[]"));
            mvc.perform(get("/v3/api-docs").with(user(role).roles(role))).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"))
                .andExpect(jsonPath("$.paths['/api/pledges'].get.security[0].basicAuth").isArray());
            mvc.perform(get("/swagger-ui/index.html").with(user(role).roles(role))).andExpect(status().isOk());
        }
        mvc.perform(get("/v3/api-docs").with(user("USER").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/pledges/999").with(httpBasic("ADMIN", "test-password"))).andExpect(status().isBadRequest()).andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(get("/api/pledges/not-a-number").with(httpBasic("ADMIN", "test-password"))).andExpect(status().isBadRequest());
        Pledge p = pledges.saveAndFlush(ServiceTests.valid());
        mvc.perform(get("/api/pledges/" + p.getId()).with(httpBasic("ADMIN", "test-password"))).andExpect(status().isOk()).andExpect(jsonPath("$.name").value(" Watch "));
    }

    @Test void mvcPagesAndRoleChange() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(view().name("login"));
        mvc.perform(get("/register")).andExpect(status().isOk());
        mvc.perform(get("/").with(user("USER").roles("USER"))).andExpect(redirectedUrl("/pledges"));
        mvc.perform(get("/about").with(user("USER").roles("USER"))).andExpect(status().isOk());
        for (PledgeStatus status : PledgeStatus.values()) {
            Pledge p = ServiceTests.valid(); p.setStatus(status); p.setSalePrice(java.math.BigDecimal.TEN); pledges.save(p);
        }
        mvc.perform(get("/pledges?sort=amount").with(user("USER").roles("USER")))
            .andExpect(status().isOk()).andExpect(model().attribute("sort", "name"))
            .andExpect(model().attribute("pledges", org.hamcrest.Matchers.hasSize(1)));
        mvc.perform(get("/statistics").with(user("EMPLOYEE").roles("EMPLOYEE"))).andExpect(status().isOk())
            .andExpect(model().attribute("active", 1L)).andExpect(model().attribute("sold", 1L));
        mvc.perform(get("/admin/users").with(user("EMPLOYEE").roles("EMPLOYEE"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/users").with(user("ADMIN").roles("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/pledges/add").with(user("USER").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(get("/pledges/add").with(user("EMPLOYEE").roles("EMPLOYEE"))).andExpect(status().isOk());
        mvc.perform(post("/pledges/save").with(user("EMPLOYEE").roles("EMPLOYEE"))).andExpect(status().isForbidden());
        User employee = users.findByUsername("EMPLOYEE").orElseThrow(); employee.setRole(Role.USER); users.saveAndFlush(employee);
        mvc.perform(get("/statistics").with(user("EMPLOYEE").roles("EMPLOYEE"))).andExpect(redirectedUrl("/login?roleChanged"));
        mvc.perform(get("/api/pledges").with(httpBasic("EMPLOYEE", "test-password"))).andExpect(status().isForbidden());
    }

    @Test void formsSaveEditDeleteRegisterAndChangeRole() throws Exception {
        mvc.perform(post("/register").with(csrf()).param("username", "newuser").param("password", "secret123"))
            .andExpect(redirectedUrl("/login?registered"));
        assertEquals(Role.USER, users.findByUsername("newuser").orElseThrow().getRole());
        mvc.perform(post("/register").with(csrf()).param("username", "admin").param("password", "secret123"))
            .andExpect(view().name("register")).andExpect(model().attributeExists("error"));
        mvc.perform(post("/pledges/save").with(user("EMPLOYEE").roles("EMPLOYEE")).with(csrf())
            .param("name", "Watch").param("category", "Gold").param("amount", "100")
            .param("pledgeDate", java.time.LocalDate.now().minusDays(2).toString())
            .param("returnDate", java.time.LocalDate.now().plusDays(1).toString()).param("status", "ACTIVE")
            .param("imageUrl", "https://untrusted.example/test"))
            .andExpect(redirectedUrl("/pledges"));
        Pledge p = pledges.findAll().getFirst(); assertNull(p.getImageUrl());
        mvc.perform(get("/pledges/edit/"+p.getId()).with(user("ADMIN").roles("ADMIN"))).andExpect(view().name("pledge-form"));
        mvc.perform(post("/pledges/save").with(user("ADMIN").roles("ADMIN")).with(csrf()).param("amount", "oops"))
            .andExpect(view().name("pledge-form")).andExpect(model().attributeExists("error"));
        mvc.perform(post("/pledges/delete/"+p.getId()).with(user("ADMIN").roles("ADMIN")).with(csrf()))
            .andExpect(redirectedUrl("/pledges")); assertFalse(pledges.existsById(p.getId()));
        Long id = users.findByUsername("newuser").orElseThrow().getId();
        mvc.perform(post("/admin/users/"+id+"/role").with(user("ADMIN").roles("ADMIN")).with(csrf()).param("role", "EMPLOYEE"))
            .andExpect(redirectedUrl("/admin/users")); assertEquals(Role.EMPLOYEE, users.findById(id).orElseThrow().getRole());
    }
}
