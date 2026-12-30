package com.hugocorrales.apachas;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.hugocorrales.apachas.user.AppUser;
import com.hugocorrales.apachas.user.CurrentUser;
import com.hugocorrales.apachas.user.UserService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Recorre la API completa contra una base de datos real (H2 en local, PostgreSQL en CI). */
@SpringBootTest(properties = "apachas.demo-data=false")
@AutoConfigureMockMvc
class ApiIntegrationTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    UserService userService;
    @Autowired
    JsonMapper json;

    CurrentUser ana;
    CurrentUser luis;

    @BeforeEach
    void createUsers() {
        ana = newUser("Ana");
        luis = newUser("Luis");
    }

    // --- Sesión y seguridad ---

    @Test
    void registroLoginYLogout() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "password": "secreta123", "displayName": "Eva"}""".formatted(email.toUpperCase())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mvc.perform(post("/api/auth/login").with(csrf()).param("email", email).param("password", "incorrecta"))
                .andExpect(status().isUnauthorized());

        MockHttpSession session = (MockHttpSession) mvc.perform(post("/api/auth/login").with(csrf())
                        .param("email", email).param("password", "secreta123"))
                .andExpect(status().isNoContent()).andReturn().getRequest().getSession();
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.displayName").value("Eva"));

        mvc.perform(post("/api/auth/logout").session(session).with(csrf())).andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void noAdmiteCorreosRepetidosNiContrasenasDemasiadoLargas() throws Exception {
        String body = """
                {"email": "%s", "password": "%s", "displayName": "Eva"}""";
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted(ana.email(), "secreta123"))).andExpect(status().isConflict());
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("largo@example.com", "ñ".repeat(40)))).andExpect(status().isBadRequest());
    }

    @Test
    void sinSesionNoSeEntraYSinTokenCsrfNoSeEscribe() throws Exception {
        mvc.perform(get("/api/groups")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/groups").with(user(ana)).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isForbidden());
    }

    @Test
    void quienNoEsDelGrupoNoPuedeVerNiTocarNada() throws Exception {
        Group group = newGroup("Marta");
        long expense = addExpense(group, 1000, group.id(0), "EQUAL", equal(group));
        String base = "/api/groups/" + group.id;

        for (String path : List.of("", "/summary", "/expenses", "/payments", "/activity", "/expenses/export")) {
            call(HttpMethod.GET, base + path, luis, null).andExpect(status().isNotFound());
        }
        call(HttpMethod.DELETE, base + "/expenses/" + expense, luis, null).andExpect(status().isNotFound());
        call(HttpMethod.POST, base + "/payments", luis, payment(group.id(1), group.id(0), 100))
                .andExpect(status().isNotFound());
        call(HttpMethod.DELETE, base, luis, null).andExpect(status().isNotFound());
    }

    /** Ana está en los dos grupos, pero un gasto de uno no se puede alcanzar a través del otro. */
    @Test
    void noSePuedenMezclarDatosDeDosGrupos() throws Exception {
        Group one = newGroup("Marta");
        Group two = newGroup("Pablo");
        long expense = addExpense(one, 1000, one.id(0), "EQUAL", equal(one));

        call(HttpMethod.DELETE, "/api/groups/" + two.id + "/expenses/" + expense, ana, null)
                .andExpect(status().isNotFound());
        call(HttpMethod.POST, "/api/groups/" + two.id + "/expenses", ana,
                expense(1000, one.id(1), "EQUAL", equal(two), null)).andExpect(status().isBadRequest());
        call(HttpMethod.POST, "/api/groups/" + two.id + "/payments", ana, payment(two.id(0), one.id(1), 100))
                .andExpect(status().isBadRequest());
    }

    // --- Gastos, saldos y pagos ---

    @Test
    void delGastoAlPagoYACuentasSaldadas() throws Exception {
        Group group = newGroup("Marta", "Pablo");
        addExpense(group, 9000, group.id(0), "EQUAL", equal(group));

        JsonNode summary = read(call(HttpMethod.GET, "/api/groups/" + group.id + "/summary", ana, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCents").value(9000))
                .andExpect(jsonPath("$.balances[0].netCents").value(6000))
                .andExpect(jsonPath("$.balances[1].netCents").value(-3000))
                .andExpect(jsonPath("$.optimal").value(true))
                .andExpect(jsonPath("$.transfers", hasSize(2))));
        call(HttpMethod.GET, "/api/groups", ana, null).andExpect(jsonPath("$[0].myBalanceCents").value(6000));

        for (JsonNode t : summary.get("transfers")) {
            call(HttpMethod.POST, "/api/groups/" + group.id + "/payments", ana, payment(t.get("fromId").asLong(),
                    t.get("toId").asLong(), t.get("amountCents").asLong())).andExpect(status().isCreated());
        }
        call(HttpMethod.GET, "/api/groups/" + group.id + "/summary", ana, null)
                .andExpect(jsonPath("$.transfers", hasSize(0)))
                .andExpect(jsonPath("$.balances[0].netCents").value(0));

        long paymentId = read(call(HttpMethod.GET, "/api/groups/" + group.id + "/payments", ana, null))
                .get(0).get("id").asLong();
        call(HttpMethod.DELETE, "/api/groups/" + group.id + "/payments/" + paymentId, ana, null)
                .andExpect(status().isNoContent());
        call(HttpMethod.GET, "/api/groups/" + group.id + "/summary", ana, null)
                .andExpect(jsonPath("$.transfers", hasSize(1)));
    }

    @Test
    void editarCambiaParticipantesYDetectaEdicionesSimultaneas() throws Exception {
        Group group = newGroup("Marta", "Pablo");
        long id = addExpense(group, 9000, group.id(0), "EQUAL", equal(group));
        String url = "/api/groups/" + group.id + "/expenses/" + id;
        String twoPeople = "[{\"memberId\": %d, \"weight\": 1000}, {\"memberId\": %d, \"weight\": 8000}]"
                .formatted(group.id(0), group.id(1));

        call(HttpMethod.PUT, url, ana, expense(9000, group.id(0), "EXACT", twoPeople, 0L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shares", hasSize(2)))
                .andExpect(jsonPath("$.shares[1].amountCents").value(8000))
                .andExpect(jsonPath("$.version").value(1));

        // Cambiar únicamente el reparto también tiene que subir la versión.
        String otherSplit = twoPeople.replace("1000", "2000").replace("8000", "7000");
        call(HttpMethod.PUT, url, ana, expense(9000, group.id(0), "EXACT", otherSplit, 1L))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));

        call(HttpMethod.PUT, url, ana, expense(5000, group.id(0), "EQUAL", equal(group), 1L))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("Otra persona")));
    }

    @Test
    void buscaFiltraYTrataLosComodinesComoTexto() throws Exception {
        Group group = newGroup("Marta");
        addExpense(group, 1000, group.id(0), "EQUAL", equal(group));
        String url = "/api/groups/" + group.id + "/expenses";

        call(HttpMethod.GET, url + "?q=CENA", ana, null).andExpect(jsonPath("$.totalItems").value(1));
        call(HttpMethod.GET, url + "?q=%25", ana, null).andExpect(jsonPath("$.totalItems").value(0));
        call(HttpMethod.GET, url + "?category=FOOD", ana, null).andExpect(jsonPath("$.totalItems").value(1));
        call(HttpMethod.GET, url + "?category=HOME", ana, null).andExpect(jsonPath("$.totalItems").value(0));
        call(HttpMethod.GET, url + "?category=NADA", ana, null).andExpect(status().isBadRequest());
    }

    @Test
    void elCsvNoEjecutaFormulas() throws Exception {
        Group group = newGroup("=Marta\"");
        addExpense(group, 123456, group.id(0), "EQUAL", equal(group));

        call(HttpMethod.GET, "/api/groups/" + group.id + "/expenses/export", ana, null)
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"'=Marta\"\"\"")))
                .andExpect(content().string(containsString("1234,56;617,28;617,28")));
    }

    // --- Personas e invitaciones ---

    @Test
    void laInvitacionPermiteReclamarUnNombreConSusGastos() throws Exception {
        Group group = newGroup("Luisito");
        addExpense(group, 1000, group.id(0), "EQUAL", equal(group));
        String invite = "/api/invites/" + group.code;

        call(HttpMethod.GET, invite, luis, null)
                .andExpect(jsonPath("$.alreadyMember").value(false))
                .andExpect(jsonPath("$.unclaimed", hasSize(1)));
        call(HttpMethod.POST, invite + "/join", luis, "{\"memberId\": %d}".formatted(group.id(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members", hasSize(2)))
                .andExpect(jsonPath("$.members[1].me").value(true));
        call(HttpMethod.GET, "/api/groups", luis, null).andExpect(jsonPath("$[0].myBalanceCents").value(-500));

        // El hueco ya está ocupado para cualquier otra persona.
        call(HttpMethod.POST, invite + "/join", newUser("Intruso"), "{\"memberId\": %d}".formatted(group.id(1)))
                .andExpect(status().isConflict());
        // Con el mismo nombre que otra persona, entra con un número detrás.
        call(HttpMethod.POST, invite + "/join", newUser("ana"), "{}")
                .andExpect(jsonPath("$.members[2].name").value("ana 2"));
    }

    @Test
    void renovarLaInvitacionAnulaLaAnterior() throws Exception {
        Group group = newGroup();
        call(HttpMethod.POST, "/api/groups/" + group.id + "/invite", ana, null).andExpect(status().isOk());
        call(HttpMethod.GET, "/api/invites/" + group.code, luis, null).andExpect(status().isNotFound());
    }

    @Test
    void soloSePuedeQuitarAQuienNoTieneMovimientos() throws Exception {
        Group group = newGroup("Marta", "Pablo");
        addExpense(group, 1000, group.id(0), "EQUAL",
                "[{\"memberId\": %d, \"weight\": 1}]".formatted(group.id(1)));
        String url = "/api/groups/" + group.id + "/members/";

        call(HttpMethod.DELETE, url + group.id(1), ana, null).andExpect(status().isConflict());
        call(HttpMethod.DELETE, url + group.id(2), ana, null).andExpect(status().isNoContent());
        call(HttpMethod.DELETE, url + group.id(0), ana, null).andExpect(status().isConflict());
    }

    @Test
    void soloQuienCreoElGrupoPuedeBorrarlo() throws Exception {
        Group group = newGroup("Marta");
        addExpense(group, 1000, group.id(0), "EQUAL", equal(group));
        call(HttpMethod.POST, "/api/groups/" + group.id + "/payments", ana, payment(group.id(1), group.id(0), 200));
        call(HttpMethod.POST, "/api/invites/" + group.code + "/join", luis, "{}").andExpect(status().isOk());

        call(HttpMethod.DELETE, "/api/groups/" + group.id, luis, null).andExpect(status().isForbidden());
        call(HttpMethod.DELETE, "/api/groups/" + group.id, ana, null).andExpect(status().isNoContent());
        call(HttpMethod.GET, "/api/groups/" + group.id, ana, null).andExpect(status().isNotFound());
    }

    @Test
    void losErroresDeValidacionDicenQueCampoFalla() throws Exception {
        call(HttpMethod.POST, "/api/groups", ana, "{\"name\": \" \", \"currency\": \"EUR\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("Ponle un nombre al grupo."));
        call(HttpMethod.POST, "/api/groups", ana,
                "{\"name\": \"Viaje\", \"currency\": \"EUR\", \"memberNames\": [\"ANA\"]}")
                .andExpect(status().isBadRequest());
    }

    // --- Ayudas ---

    private record Group(long id, String code, List<Long> memberIds) {
        long id(int index) {
            return memberIds.get(index);
        }
    }

    private CurrentUser newUser(String name) {
        AppUser user = userService.register(UUID.randomUUID() + "@example.com", "secreta123", name);
        return new CurrentUser(user.getId(), user.getEmail(), user.getDisplayName(), user.getPasswordHash());
    }

    /** Grupo creado por Ana, que siempre es la persona 0. */
    private Group newGroup(String... others) throws Exception {
        String body = "{\"name\": \"Viaje\", \"currency\": \"EUR\", \"memberNames\": %s}"
                .formatted(json.writeValueAsString(others));
        JsonNode node = read(call(HttpMethod.POST, "/api/groups", ana, body).andExpect(status().isCreated()));
        List<Long> ids = new ArrayList<>();
        node.get("members").forEach(m -> ids.add(m.get("id").asLong()));
        return new Group(node.get("id").asLong(), node.get("inviteCode").asString(), ids);
    }

    private long addExpense(Group group, long cents, long payer, String type, String participants) throws Exception {
        return read(call(HttpMethod.POST, "/api/groups/" + group.id + "/expenses", ana,
                expense(cents, payer, type, participants, null)).andExpect(status().isCreated())).get("id").asLong();
    }

    private static String equal(Group group) {
        return group.memberIds.stream().map(id -> "{\"memberId\": " + id + ", \"weight\": 1}").toList().toString();
    }

    private static String expense(long cents, long payer, String type, String participants, Long version) {
        return """
                {"description": "Cena", "amountCents": %d, "payerId": %d, "spentOn": "2026-07-04",
                 "category": "FOOD", "splitType": "%s", "participants": %s, "version": %s}"""
                .formatted(cents, payer, type, participants, version);
    }

    private static String payment(long from, long to, long cents) {
        return "{\"fromId\": %d, \"toId\": %d, \"amountCents\": %d, \"paidOn\": \"2026-07-05\"}"
                .formatted(from, to, cents);
    }

    private ResultActions call(HttpMethod method, String url, CurrentUser as, String body) throws Exception {
        var request = MockMvcRequestBuilders.request(method, java.net.URI.create(url)).with(user(as)).with(csrf());
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request);
    }

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
