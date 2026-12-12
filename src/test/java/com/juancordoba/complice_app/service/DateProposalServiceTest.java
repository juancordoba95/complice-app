package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.dto.OptionCategory;
import com.juancordoba.complice_app.dto.PlaceOption;
import com.juancordoba.complice_app.dto.SelectProposalRequest;
import com.juancordoba.complice_app.entity.Couple;
import com.juancordoba.complice_app.entity.DateProposal;
import com.juancordoba.complice_app.entity.PreferenceCategory;
import com.juancordoba.complice_app.entity.Taste;
import com.juancordoba.complice_app.exception.InvalidProposalException;
import com.juancordoba.complice_app.exception.MissingPreferencesException;
import com.juancordoba.complice_app.exception.NoActiveCoupleException;
import com.juancordoba.complice_app.exception.PlacesSearchException;
import com.juancordoba.complice_app.exception.ProposalAlreadyExistsException;
import com.juancordoba.complice_app.exception.ProposalNotFoundException;
import com.juancordoba.complice_app.exception.ProposalNotOwnedException;
import com.juancordoba.complice_app.repository.DateProposalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.ObjectMapper;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// Tests unitarios de DateProposalService: repositorio y servicios mockeados con Mockito,
// y Geoapify simulado con MockRestServiceServer (no hay red ni base de datos).
// Los números de caso (#1 a #24) son los de la lista armada el 11/12; los "extra" salen de leer el código.
@ExtendWith(MockitoExtension.class)
class DateProposalServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long PARTNER_ID = 2L;
    private static final Long COUPLE_ID = 10L;
    // Ubicación del usuario en los tests (Obelisco, Buenos Aires)
    private static final double LAT = -34.6037;
    private static final double LNG = -58.3816;
    // Metros por grado de latitud, para ubicar lugares a una distancia conocida hacia el norte
    private static final double METERS_PER_DEGREE = 111_195;

    @Mock
    private DateProposalRepository dateProposalRepository;
    @Mock
    private CoupleService coupleService;
    @Mock
    private PreferenceService preferenceService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private DateProposalService service;
    private MockRestServiceServer geoapify;
    // URL (decodificada) con la que el servicio llamó a Geoapify
    private final AtomicReference<String> geoapifyUrl = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        service = new DateProposalService(dateProposalRepository, coupleService, preferenceService, objectMapper);
        ReflectionTestUtils.setField(service, "apiKey", "test-key");
        // El RestTemplate se crea adentro del servicio: se toma por reflexión para simular Geoapify sin tocar el código
        RestTemplate restTemplate = (RestTemplate) ReflectionTestUtils.getField(service, "restTemplate");
        geoapify = MockRestServiceServer.bindTo(restTemplate).build();

        Couple couple = new Couple();
        couple.setId(COUPLE_ID);
        couple.setUser1Id(USER_ID);
        couple.setUser2Id(PARTNER_ID);
        // lenient: los tests de "sin pareja" pisan este stub
        lenient().when(coupleService.getActiveCouple(USER_ID)).thenReturn(couple);
    }

    // ---------- Helpers ----------

    // Lugar de Geoapify a cierta distancia al norte del usuario
    private record Place(String id, String name, String address, int metersNorth, List<String> categories) {
    }

    private static Place place(String id, String name, int metersNorth, String... categories) {
        return new Place(id, name, "Dirección " + name, metersNorth, List.of(categories));
    }

    private String geoapifyJson(Place... places) {
        List<Map<String, Object>> features = new ArrayList<>();
        for (Place place : places) {
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("place_id", place.id());
            properties.put("name", place.name());
            properties.put("formatted", place.address());
            properties.put("lat", LAT + place.metersNorth() / METERS_PER_DEGREE);
            properties.put("lon", LNG);
            properties.put("categories", place.categories());
            features.add(Map.of("properties", properties));
        }
        return objectMapper.writeValueAsString(Map.of("features", features));
    }

    private void expectGeoapify(Place... places) {
        geoapify.expect(request -> geoapifyUrl.set(URLDecoder.decode(request.getURI().toString(), StandardCharsets.UTF_8)))
                .andRespond(withSuccess(geoapifyJson(places), MediaType.APPLICATION_JSON));
    }

    // Categorías de Geoapify que se mandaron en la búsqueda
    private Set<String> requestedCategories() {
        String url = geoapifyUrl.get();
        String value = url.substring(url.indexOf("categories=") + "categories=".length());
        value = value.substring(0, value.indexOf('&'));
        return Set.of(value.split(","));
    }

    private List<PlaceOption> getOptions(OptionCategory category, Collection<String> tastes, int radiusKm, String budget) {
        return service.getOptions(USER_ID, LAT, LNG, category, tastes, radiusKm, budget, null);
    }

    private static DateProposal historyEntry(String placeId, String name, String address) {
        DateProposal proposal = new DateProposal();
        proposal.setCoupleId(COUPLE_ID);
        proposal.setPlaceId(placeId);
        proposal.setPlaceName(name);
        proposal.setPlaceAddress(address);
        proposal.setCategory(PreferenceCategory.FOOD);
        proposal.setCreatedAt(LocalDateTime.now());
        return proposal;
    }

    private static List<String> ids(List<PlaceOption> options) {
        return options.stream().map(PlaceOption::getPlaceId).toList();
    }

    // ---------- Tests ----------

    @Nested
    @DisplayName("Filtro de presupuesto")
    class Budget {

        @Test
        @DisplayName("#1-3 Con presupuesto LOW le pide a Geoapify que descarte los lugares con entrada paga")
        void lowBudgetAsksGeoapifyToSkipPaidPlaces() {
            expectGeoapify(place("p1", "Museo", 500, "entertainment.museum"));

            getOptions(OptionCategory.CULTURE, List.of("MUSEUM"), 5, "LOW");

            assertThat(geoapifyUrl.get()).contains("&conditions=no_fee");
            geoapify.verify();
        }

        @Test
        @DisplayName("#4 Con presupuesto MEDIUM no filtra por entrada paga")
        void higherBudgetDoesNotFilterByFee() {
            expectGeoapify(place("p1", "Museo", 500, "entertainment.museum"));

            getOptions(OptionCategory.CULTURE, List.of("MUSEUM"), 5, "MEDIUM");

            assertThat(geoapifyUrl.get()).doesNotContain("conditions=no_fee");
        }

        @Test
        @DisplayName("extra: deja afuera de la búsqueda los gustos cuyo presupuesto mínimo no entra")
        void leavesOutTastesAboveBudget() {
            expectGeoapify(place("p1", "Café", 500, "catering.cafe"));

            getOptions(OptionCategory.FOOD, List.of("CAFE", "SUSHI"), 5, "LOW");

            assertThat(requestedCategories())
                    .contains("catering.cafe")
                    .doesNotContain("catering.restaurant.sushi", "catering.restaurant.japanese");
        }

        @Test
        @DisplayName("extra: si ningún gusto entra en el presupuesto, lanza InvalidProposalException sin llamar a Geoapify")
        void throwsWhenNoTasteFitsBudget() {
            assertThatThrownBy(() -> getOptions(OptionCategory.FOOD, List.of("SUSHI"), 5, "LOW"))
                    .isInstanceOf(InvalidProposalException.class);
            geoapify.verify();
        }
    }

    @Nested
    @DisplayName("Sin repetir el historial")
    class History {

        @Test
        @DisplayName("#5 Excluye un lugar cuyo id de Geoapify ya está en el historial de la pareja")
        void excludesPlaceWhoseIdIsInHistory() {
            when(dateProposalRepository.findByCoupleIdOrderByCreatedAtDesc(COUPLE_ID))
                    .thenReturn(List.of(historyEntry("p1", "Otro nombre", "Otra dirección")));
            expectGeoapify(place("p1", "Café A", 100, "catering.cafe"), place("p2", "Café B", 200, "catering.cafe"));

            List<PlaceOption> options = getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "LOW");

            assertThat(ids(options)).containsExactly("p2");
        }

        @Test
        @DisplayName("#6 Excluye un lugar si coincide en nombre y dirección con una entrada vieja sin id")
        void excludesOldEntryWithoutIdMatchingNameAndAddress() {
            when(dateProposalRepository.findByCoupleIdOrderByCreatedAtDesc(COUPLE_ID))
                    .thenReturn(List.of(historyEntry(null, "Café A", "Dirección Café A")));
            expectGeoapify(place("p1", "Café A", 100, "catering.cafe"), place("p2", "Café B", 200, "catering.cafe"));

            List<PlaceOption> options = getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "LOW");

            assertThat(ids(options)).containsExactly("p2");
        }

        @Test
        @DisplayName("#7 No excluye un lugar que solo coincide en nombre, no en dirección")
        void keepsPlaceMatchingOnlyByName() {
            when(dateProposalRepository.findByCoupleIdOrderByCreatedAtDesc(COUPLE_ID))
                    .thenReturn(List.of(historyEntry(null, "Café A", "Otra dirección")));
            expectGeoapify(place("p1", "Café A", 100, "catering.cafe"));

            List<PlaceOption> options = getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "LOW");

            assertThat(ids(options)).containsExactly("p1");
        }

        @Test
        @DisplayName("#8 Lee solo el historial de la pareja del usuario (el filtro por pareja está en la consulta)")
        void readsOnlyOwnCoupleHistory() {
            expectGeoapify(place("p1", "Café A", 100, "catering.cafe"));

            getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "LOW");

            verify(dateProposalRepository).findByCoupleIdOrderByCreatedAtDesc(COUPLE_ID);
        }

        @Test
        @DisplayName("#9 Con el historial vacío no excluye nada")
        void emptyHistoryExcludesNothing() {
            expectGeoapify(place("p1", "Café A", 100, "catering.cafe"),
                    place("p2", "Café B", 200, "catering.cafe"),
                    place("p3", "Café C", 300, "catering.cafe"));

            List<PlaceOption> options = getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "LOW");

            assertThat(ids(options)).containsExactlyInAnyOrder("p1", "p2", "p3");
        }

        @Test
        @DisplayName("extra: excluye los lugares ya mostrados que llegan en exclude")
        void excludesPlacesAlreadyShown() {
            expectGeoapify(place("p1", "Café A", 100, "catering.cafe"), place("p2", "Café B", 200, "catering.cafe"));

            List<PlaceOption> options = service.getOptions(USER_ID, LAT, LNG, OptionCategory.FOOD, List.of("CAFE"),
                    5, "LOW", List.of("p1"));

            assertThat(ids(options)).containsExactly("p2");
        }
    }

    @Nested
    @DisplayName("Sorpréndanos (combinación de gustos)")
    class Surprise {

        @Test
        @DisplayName("#10 Si tienen gustos en común, busca solo con esos")
        void usesOnlyCommonTastes() {
            when(preferenceService.getTastes(USER_ID)).thenReturn(EnumSet.of(Taste.CAFE, Taste.PIZZA));
            when(preferenceService.getTastes(PARTNER_ID)).thenReturn(EnumSet.of(Taste.CAFE, Taste.MUSEUM));
            expectGeoapify(place("p1", "Café A", 100, "catering.cafe"));

            getOptions(OptionCategory.SURPRISE, null, 5, "MEDIUM");

            assertThat(requestedCategories()).containsExactly("catering.cafe");
        }

        @Test
        @DisplayName("#11 Si no tienen nada en común, usa los gustos de cualquiera de los dos")
        void usesUnionWhenNothingInCommon() {
            when(preferenceService.getTastes(USER_ID)).thenReturn(EnumSet.of(Taste.CAFE));
            when(preferenceService.getTastes(PARTNER_ID)).thenReturn(EnumSet.of(Taste.MUSEUM));
            expectGeoapify(place("p1", "Café A", 100, "catering.cafe"));

            getOptions(OptionCategory.SURPRISE, null, 5, "MEDIUM");

            assertThat(requestedCategories()).containsExactlyInAnyOrder("catering.cafe", "entertainment.museum");
        }

        @Test
        @DisplayName("#12 Si ninguno cargó gustos, lanza MissingPreferencesException")
        void throwsWhenNobodyLoadedTastes() {
            when(preferenceService.getTastes(USER_ID)).thenReturn(EnumSet.noneOf(Taste.class));
            when(preferenceService.getTastes(PARTNER_ID)).thenReturn(EnumSet.noneOf(Taste.class));

            assertThatThrownBy(() -> getOptions(OptionCategory.SURPRISE, null, 5, "MEDIUM"))
                    .isInstanceOf(MissingPreferencesException.class);
        }

        @Test
        @DisplayName("extra: si lo común no entra en el presupuesto, usa los gustos de cualquiera que sí entren")
        void fallsBackToUnionWhenCommonTastesAreOverBudget() {
            when(preferenceService.getTastes(USER_ID)).thenReturn(EnumSet.of(Taste.SUSHI, Taste.CAFE));
            when(preferenceService.getTastes(PARTNER_ID)).thenReturn(EnumSet.of(Taste.SUSHI, Taste.PARK));
            expectGeoapify(place("p1", "Café A", 100, "catering.cafe"));

            getOptions(OptionCategory.SURPRISE, null, 5, "LOW");

            assertThat(requestedCategories()).containsExactlyInAnyOrder("catering.cafe", "leisure.park");
        }
    }

    @Nested
    @DisplayName("Cantidad y orden de las opciones")
    class OptionsCountAndOrder {

        @Test
        @DisplayName("#13 Si hay más de 3 lugares válidos, devuelve exactamente 3")
        void returnsExactlyThreeWhenMoreAreAvailable() {
            expectGeoapify(place("p1", "A", 900, "catering.cafe"), place("p2", "B", 300, "catering.cafe"),
                    place("p3", "C", 2000, "catering.cafe"), place("p4", "D", 100, "catering.cafe"),
                    place("p5", "E", 1500, "catering.cafe"), place("p6", "F", 600, "catering.cafe"));

            List<PlaceOption> options = getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "LOW");

            assertThat(options).hasSize(3);
            assertThat(ids(options)).doesNotHaveDuplicates();
        }

        @Test
        @DisplayName("#14 Si quedan menos de 3, devuelve los que hay")
        void returnsWhatIsLeftWhenFewerThanThree() {
            expectGeoapify(place("p1", "A", 100, "catering.cafe"), place("p2", "B", 200, "catering.cafe"));

            List<PlaceOption> options = getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "LOW");

            assertThat(ids(options)).containsExactlyInAnyOrder("p1", "p2");
        }

        @Test
        @DisplayName("#15 Si no queda ninguno, devuelve una lista vacía (no lanza excepción)")
        void returnsEmptyListWhenNothingIsLeft() {
            expectGeoapify();

            List<PlaceOption> options = getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "LOW");

            assertThat(options).isEmpty();
        }

        @Test
        @DisplayName("#16a Devuelve las opciones ordenadas de la más cercana a la más lejana")
        void sortsOptionsByDistance() {
            expectGeoapify(place("p1", "A", 900, "catering.cafe"), place("p2", "B", 300, "catering.cafe"),
                    place("p3", "C", 2000, "catering.cafe"), place("p4", "D", 100, "catering.cafe"),
                    place("p5", "E", 1500, "catering.cafe"), place("p6", "F", 600, "catering.cafe"));

            List<PlaceOption> options = getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "LOW");

            assertThat(options).extracting(PlaceOption::getDistanceMeters).isSorted();
        }

        @Test
        @DisplayName("#16b Hasta 10 km le pide a Geoapify ordenar por cercanía")
        void usesProximityBiasUpToTenKm() {
            expectGeoapify(place("p1", "A", 100, "catering.cafe"));

            getOptions(OptionCategory.FOOD, List.of("CAFE"), 10, "LOW");

            assertThat(geoapifyUrl.get()).contains("&bias=proximity:" + LNG + "," + LAT).contains("&limit=60");
        }

        @Test
        @DisplayName("#16c Más de 10 km no ordena por cercanía y pide más resultados")
        void skipsProximityBiasBeyondTenKm() {
            expectGeoapify(place("p1", "A", 100, "catering.cafe"));

            getOptions(OptionCategory.FOOD, List.of("CAFE"), 11, "LOW");

            assertThat(geoapifyUrl.get()).doesNotContain("bias=proximity").contains("&limit=100");
        }

        @Test
        @DisplayName("extra: descarta los lugares que quedan fuera del radio pedido")
        void discardsPlacesOutsideRadius() {
            expectGeoapify(place("near", "Cerca", 4_000, "catering.cafe"), place("far", "Lejos", 6_000, "catering.cafe"));

            List<PlaceOption> options = getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "LOW");

            assertThat(ids(options)).containsExactly("near");
        }

        @Test
        @DisplayName("extra: descarta los lugares sin nombre o sin id")
        void discardsPlacesWithoutNameOrId() {
            expectGeoapify(place("p1", "", 100, "catering.cafe"), place(null, "Sin id", 200, "catering.cafe"),
                    place("p3", "Café", 300, "catering.cafe"));

            List<PlaceOption> options = getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "LOW");

            assertThat(ids(options)).containsExactly("p3");
        }

        @Test
        @DisplayName("extra: asigna el gusto de la categoría más específica (heladería gana sobre café)")
        void assignsMostSpecificTaste() {
            expectGeoapify(place("p1", "Heladería", 100, "catering.cafe", "catering.cafe.ice_cream"));

            List<PlaceOption> options = getOptions(OptionCategory.FOOD, List.of("CAFE", "ICE_CREAM"), 5, "LOW");

            assertThat(options).singleElement().extracting(PlaceOption::getTaste).isEqualTo(Taste.ICE_CREAM);
        }
    }

    @Nested
    @DisplayName("Llamada a Geoapify")
    class GeoapifyCall {

        @Test
        @DisplayName("#17 Le pasa las categorías, el radio, la ubicación y la API key")
        void sendsCategoriesRadiusAndLocation() {
            expectGeoapify(place("p1", "Parque", 100, "leisure.park"));

            getOptions(OptionCategory.OUTDOOR, List.of("PARK"), 7, "LOW");

            assertThat(geoapifyUrl.get())
                    .startsWith("https://api.geoapify.com/v2/places?")
                    .contains("categories=leisure.park&")
                    .contains("filter=circle:" + LNG + "," + LAT + ",7000")
                    .contains("apiKey=test-key");
        }

        @Test
        @DisplayName("#18 Si Geoapify falla, lanza PlacesSearchException en vez de un error crudo")
        void wrapsGeoapifyFailure() {
            geoapify.expect(request -> { }).andRespond(withServerError());

            assertThatThrownBy(() -> getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "LOW"))
                    .isInstanceOf(PlacesSearchException.class);
        }
    }

    @Nested
    @DisplayName("Errores de negocio")
    class BusinessErrors {

        @Test
        @DisplayName("#19 Sin pareja activa propaga NoActiveCoupleException (409) y no consulta nada más")
        void propagatesNoActiveCouple() {
            when(coupleService.getActiveCouple(USER_ID)).thenThrow(new NoActiveCoupleException("sin pareja"));

            assertThatThrownBy(() -> getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "LOW"))
                    .isInstanceOf(NoActiveCoupleException.class);
            verifyNoInteractions(dateProposalRepository, preferenceService);
        }

        @Test
        @DisplayName("#20a Un gusto que no existe lanza InvalidProposalException (400)")
        void rejectsUnknownTaste() {
            assertThatThrownBy(() -> getOptions(OptionCategory.FOOD, List.of("CHORIPAN"), 5, "LOW"))
                    .isInstanceOf(InvalidProposalException.class)
                    .hasMessageContaining("CHORIPAN");
        }

        @Test
        @DisplayName("#20b Un gusto de otra categoría lanza InvalidProposalException (400)")
        void rejectsTasteFromAnotherCategory() {
            assertThatThrownBy(() -> getOptions(OptionCategory.FOOD, List.of("MUSEUM"), 5, "LOW"))
                    .isInstanceOf(InvalidProposalException.class);
        }

        @Test
        @DisplayName("#20c Un presupuesto inválido lanza InvalidProposalException (400)")
        void rejectsInvalidBudget() {
            assertThatThrownBy(() -> getOptions(OptionCategory.FOOD, List.of("CAFE"), 5, "GRATIS"))
                    .isInstanceOf(InvalidProposalException.class);
        }

        @Test
        @DisplayName("#20d Una distancia fuera de 1 a 50 km lanza InvalidProposalException (400)")
        void rejectsRadiusOutOfRange() {
            assertThatThrownBy(() -> getOptions(OptionCategory.FOOD, List.of("CAFE"), 0, "LOW"))
                    .isInstanceOf(InvalidProposalException.class);
            assertThatThrownBy(() -> getOptions(OptionCategory.FOOD, List.of("CAFE"), 51, "LOW"))
                    .isInstanceOf(InvalidProposalException.class);
        }
    }

    @Nested
    @DisplayName("Guardar y borrar del historial")
    class SaveAndDelete {

        private SelectProposalRequest request(String placeId) {
            SelectProposalRequest request = new SelectProposalRequest();
            request.setPlaceId(placeId);
            request.setPlaceName("Café A");
            request.setPlaceAddress("Calle 123");
            request.setCategory(PreferenceCategory.FOOD);
            return request;
        }

        @Test
        @DisplayName("#21 Guardar un lugar lo asocia a la pareja del usuario del token")
        void savesProposalForUsersCouple() {
            when(dateProposalRepository.save(any(DateProposal.class))).thenAnswer(invocation -> invocation.getArgument(0));

            DateProposal saved = service.selectProposal(USER_ID, request("p1"));

            assertThat(saved.getCoupleId()).isEqualTo(COUPLE_ID);
            assertThat(saved.getPlaceId()).isEqualTo("p1");
            assertThat(saved.getPlaceName()).isEqualTo("Café A");
            assertThat(saved.getCategory()).isEqualTo(PreferenceCategory.FOOD);
            assertThat(saved.getCreatedAt()).isNotNull();
        }

        @Test
        @DisplayName("extra: guardar un lugar que ya está en el historial lanza ProposalAlreadyExistsException (409)")
        void rejectsDuplicatePlace() {
            when(dateProposalRepository.existsByCoupleIdAndPlaceId(COUPLE_ID, "p1")).thenReturn(true);

            assertThatThrownBy(() -> service.selectProposal(USER_ID, request("p1")))
                    .isInstanceOf(ProposalAlreadyExistsException.class);
            verify(dateProposalRepository, never()).save(any());
        }

        @Test
        @DisplayName("extra: guardar sin los datos del lugar lanza InvalidProposalException (400)")
        void rejectsMissingPlaceData() {
            assertThatThrownBy(() -> service.selectProposal(USER_ID, request(" ")))
                    .isInstanceOf(InvalidProposalException.class);
            verify(dateProposalRepository, never()).save(any());
        }

        @Test
        @DisplayName("#22 Borrar una entrada propia la elimina")
        void deletesOwnProposal() {
            DateProposal own = historyEntry("p1", "Café A", "Calle 123");
            when(dateProposalRepository.findById(5L)).thenReturn(Optional.of(own));

            service.deleteProposal(USER_ID, 5L);

            verify(dateProposalRepository).delete(own);
        }

        @Test
        @DisplayName("#23 Borrar una entrada de otra pareja lanza ProposalNotOwnedException (403) y no borra")
        void refusesToDeleteOtherCouplesProposal() {
            DateProposal other = historyEntry("p1", "Café A", "Calle 123");
            other.setCoupleId(99L);
            when(dateProposalRepository.findById(5L)).thenReturn(Optional.of(other));

            assertThatThrownBy(() -> service.deleteProposal(USER_ID, 5L))
                    .isInstanceOf(ProposalNotOwnedException.class);
            verify(dateProposalRepository, never()).delete(any());
        }

        @Test
        @DisplayName("#24 Borrar una entrada que no existe lanza ProposalNotFoundException (404)")
        void failsToDeleteMissingProposal() {
            when(dateProposalRepository.findById(5L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.deleteProposal(USER_ID, 5L))
                    .isInstanceOf(ProposalNotFoundException.class);
            verify(dateProposalRepository, never()).delete(any());
        }
    }
}
