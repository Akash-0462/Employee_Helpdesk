package com.ticket.tracker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticket.tracker.entity.Category;
import com.ticket.tracker.entity.Department;
import com.ticket.tracker.entity.Role;
import com.ticket.tracker.entity.User;
import com.ticket.tracker.repository.CategoryRepository;
import com.ticket.tracker.repository.DepartmentRepository;
import com.ticket.tracker.repository.RoleRepository;
import com.ticket.tracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end test of the whole helpdesk workflow through the real security chain and H2. */
@SpringBootTest
@AutoConfigureMockMvc
class HelpdeskWorkflowTest {

    private static final String PASSWORD = "Password@123";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;
    @Autowired RoleRepository roles;
    @Autowired DepartmentRepository departments;
    @Autowired CategoryRepository categories;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;

    private Long laptopCategoryId;
    private Long itAgentId;
    private Long financeAgentId;

    @BeforeEach
    void seed() {
        if (roles.count() == 0) {
            Role admin = role("ADMIN");
            Role hr = role("HR");
            Role agent = role("AGENT");
            Role employee = role("EMPLOYEE");

            Department hrDept = department("HR");
            Department it = department("IT");
            Department finance = department("Finance");

            Category laptop = new Category();
            laptop.setCategoryName("Laptop Issue");
            laptop.setDepartment(it);
            categories.save(laptop);

            user("admin@t.com", admin, hrDept);
            user("hr@t.com", hr, hrDept);
            user("itagent@t.com", agent, it);
            user("finagent@t.com", agent, finance);
            user("emp1@t.com", employee, finance);
            user("emp2@t.com", employee, it);
        }
        laptopCategoryId = categories.findAll().get(0).getCategoryId();
        itAgentId = users.findByEmail("itagent@t.com").orElseThrow().getUserId();
        financeAgentId = users.findByEmail("finagent@t.com").orElseThrow().getUserId();
    }

    @Test
    void fullTicketLifecycle() throws Exception {
        String emp = login("emp1@t.com");
        String hr = login("hr@t.com");
        String itAgent = login("itagent@t.com");

        // 1. Employee raises a ticket: OPEN, unassigned, routed to IT through the category
        JsonNode ticket = json(send(post("/api/tickets"), emp,
                Map.of("categoryId", laptopCategoryId, "subject", "Laptop will not boot",
                        "description", "Black screen after logo", "priority", "HIGH"), 201));
        long id = ticket.get("ticketId").asLong();
        assertEquals("OPEN", ticket.get("status").asText());
        assertEquals("IT", ticket.get("departmentName").asText());
        assertTrue(ticket.get("assignedTo").isNull());
        assertTrue(ticket.get("ticketNumber").asText().startsWith("TKT-"));

        // 2. Employee cannot see the "all tickets" list; HR can
        send(get("/api/tickets"), emp, null, 403);
        send(get("/api/tickets"), hr, null, 200);

        // 3. Assignment: only an agent from the ticket's department is accepted
        send(put("/api/tickets/" + id + "/assign"), hr, Map.of("agentId", financeAgentId), 400);
        JsonNode assigned = json(send(put("/api/tickets/" + id + "/assign"), hr,
                Map.of("agentId", itAgentId), 200));
        assertEquals("ASSIGNED", assigned.get("status").asText());
        send(put("/api/tickets/" + id + "/assign"), emp, Map.of("agentId", itAgentId), 403);

        // 4. Agent works the ticket. Illegal jumps and missing comments are rejected.
        send(patch("/api/tickets/" + id + "/status"), itAgent, Map.of("status", "IN_PROGRESS"), 200);
        send(patch("/api/tickets/" + id + "/status"), itAgent, Map.of("status", "CLOSED"), 400);
        send(patch("/api/tickets/" + id + "/status"), itAgent, Map.of("status", "RESOLVED"), 400);
        JsonNode resolved = json(send(patch("/api/tickets/" + id + "/status"), itAgent,
                Map.of("status", "RESOLVED", "comment", "Replaced the faulty battery"), 200));
        assertEquals("RESOLVED", resolved.get("status").asText());

        // 5. An agent may not close; the employee confirms closure
        send(patch("/api/tickets/" + id + "/status"), itAgent, Map.of("status", "CLOSED"), 403);
        JsonNode closed = json(send(patch("/api/tickets/" + id + "/status"), emp,
                Map.of("status", "CLOSED"), 200));
        assertEquals("CLOSED", closed.get("status").asText());

        // 6. Closed tickets take no more comments
        send(post("/api/tickets/" + id + "/comments"), emp, Map.of("comment", "thanks"), 400);

        // 7. History: created, department identified, assigned, in progress, resolved, closed
        JsonNode history = json(send(get("/api/tickets/" + id + "/history"), emp, null, 200));
        assertEquals(6, history.size());
        assertEquals("CLOSED", history.get(5).get("newStatus").asText());
    }

    @Test
    void employeeReplyMovesPendingTicketBackToInProgress() throws Exception {
        String emp = login("emp1@t.com");
        String hr = login("hr@t.com");
        String itAgent = login("itagent@t.com");

        long id = json(send(post("/api/tickets"), emp,
                Map.of("categoryId", laptopCategoryId, "subject", "Need software",
                        "description", "Install IDE"), 201)).get("ticketId").asLong();
        send(put("/api/tickets/" + id + "/assign"), hr, Map.of("agentId", itAgentId), 200);
        send(patch("/api/tickets/" + id + "/status"), itAgent, Map.of("status", "IN_PROGRESS"), 200);
        send(patch("/api/tickets/" + id + "/status"), itAgent,
                Map.of("status", "PENDING_EMPLOYEE", "comment", "Which version do you need?"), 200);

        send(post("/api/tickets/" + id + "/comments"), emp, Map.of("comment", "Latest community edition"), 201);

        JsonNode after = json(send(get("/api/tickets/" + id), emp, null, 200));
        assertEquals("IN_PROGRESS", after.get("status").asText());
        assertEquals(2, json(send(get("/api/tickets/" + id + "/comments"), emp, null, 200)).size());
    }

    @Test
    void ticketsAreVisibleOnlyToOwnerAssignedAgentHrAndAdmin() throws Exception {
        String emp1 = login("emp1@t.com");
        String emp2 = login("emp2@t.com");
        String itAgent = login("itagent@t.com");
        String admin = login("admin@t.com");

        long id = json(send(post("/api/tickets"), emp1,
                Map.of("categoryId", laptopCategoryId, "subject", "Private issue",
                        "description", "Only I should see this"), 201)).get("ticketId").asLong();

        send(get("/api/tickets/" + id), emp1, null, 200);
        send(get("/api/tickets/" + id), admin, null, 200);
        send(get("/api/tickets/" + id), emp2, null, 403);      // another employee
        send(get("/api/tickets/" + id), itAgent, null, 403);   // agent not assigned to it
    }

    @Test
    void securityBasics() throws Exception {
        // no token
        mvc.perform(get("/api/tickets/my")).andExpect(status().isUnauthorized());
        // wrong password
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("email", "emp1@t.com", "password", "wrong"))))
                .andExpect(status().isUnauthorized());
        // only ADMIN manages users
        send(get("/api/users"), login("hr@t.com"), null, 403);
        send(get("/api/users"), login("admin@t.com"), null, 200);
        // the password hash is never returned
        String body = send(get("/api/users"), login("admin@t.com"), null, 200).getResponse().getContentAsString();
        assertTrue(!body.contains("password") && !body.contains("$2"));
    }

    // ------------------------------------------------------------ helpers

    private String login(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isOk())
                .andReturn();
        return json(result).get("token").asText();
    }

    private MvcResult send(MockHttpServletRequestBuilder request, String token, Object body, int expectedStatus)
            throws Exception {
        request.header("Authorization", "Bearer " + token);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(body));
        }
        return mvc.perform(request).andExpect(status().is(expectedStatus)).andReturn();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return om.readTree(result.getResponse().getContentAsString());
    }

    private Role role(String name) {
        Role r = new Role();
        r.setRoleName(name);
        return roles.save(r);
    }

    private Department department(String name) {
        Department d = new Department();
        d.setDepartmentName(name);
        return departments.save(d);
    }

    private void user(String email, Role role, Department department) {
        User u = new User();
        u.setName(email.substring(0, email.indexOf('@')));
        u.setEmail(email);
        u.setPassword(encoder.encode(PASSWORD));
        u.setRole(role);
        u.setDepartment(department);
        users.save(u);
    }
}
