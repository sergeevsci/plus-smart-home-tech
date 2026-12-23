package ru.yandex.practicum.order;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import ru.yandex.practicum.order.dto.CreateOrderRequest;
import ru.yandex.practicum.order.dto.OrderItemRequest;
import ru.yandex.practicum.order.exception.InventoryServiceUnavailableException;
import ru.yandex.practicum.order.exception.ProductServiceUnavailableException;
import ru.yandex.practicum.order.feign.InventoryClient;
import ru.yandex.practicum.order.feign.InventoryClient.ReleaseRequest;
import ru.yandex.practicum.order.feign.InventoryClient.ReserveRequest;
import ru.yandex.practicum.order.feign.InventoryClient.ReserveResponse;
import ru.yandex.practicum.order.feign.ProductClient;
import ru.yandex.practicum.order.feign.ProductClient.ProductDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@SuppressWarnings("unchecked")
class OrderServiceAcceptanceTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @MockBean
    private ProductClient products;

    @MockBean
    private InventoryClient inventory;

    @Test
    void shouldCreateOrderStoreProductSnapshotAndFindOrderByIdAndEmail() throws Exception {
        when(products.getProductById(1L)).thenReturn(
                new ProductDto(1L, "Acceptance Smart Lamp", new BigDecimal("3490.00"), true));
        when(products.getProductById(2L)).thenReturn(
                new ProductDto(2L, "Acceptance Smart Plug", new BigDecimal("1290.00"), true));
        when(inventory.reserve(any())).thenReturn(new ReserveResponse(true));
        CreateOrderRequest request = new CreateOrderRequest(
                "Acceptance Buyer",
                "acceptance-buyer@example.com",
                List.of(
                        new OrderItemRequest(1L, 1),
                        new OrderItemRequest(2L, 1),
                        new OrderItemRequest(1L, 1)
                )
        );

        MvcResult createResponse = postJson("/api/orders", request);

        assertThat(status(createResponse))
                .as("POST /api/orders должен создавать заказ и возвращать HTTP 201 Created")
                .isEqualTo(201);
        Map<String, Object> created = readMap(createResponse);
        Long orderId = asLong(created.get("id"));
        assertThat(orderId)
                .as("Созданный заказ должен содержать поле id")
                .isNotNull();
        assertThat(created.get("status"))
                .as("После успешного резервирования заказ должен сохраняться в статусе CONFIRMED")
                .isEqualTo("CONFIRMED");
        assertThat(asDecimal(created.get("totalPrice")))
                .as("order-service должен сам рассчитывать totalPrice по ценам каталога")
                .isEqualByComparingTo("8270.00");
        assertThat((List<?>) created.get("items"))
                .as("Заказ должен хранить позиции заказа")
                .hasSize(3)
                .anySatisfy(item -> assertThat((Map<String, Object>) item)
                        .as("Позиция заказа должна хранить снимок названия товара из каталога")
                        .containsEntry("productName", "Acceptance Smart Lamp"));

        verify(products).getProductById(1L);
        verify(products).getProductById(2L);
        verify(inventory).reserve(argThat(reserve -> reserve.productId() == 1L && reserve.quantity() == 2));
        verify(inventory).reserve(argThat(reserve -> reserve.productId() == 2L && reserve.quantity() == 1));
        verifyNoMoreInteractions(inventory);

        MvcResult byIdResponse = mvc.perform(get("/api/orders/{id}", orderId)).andReturn();

        assertThat(status(byIdResponse))
                .as("GET /api/orders/{id} должен возвращать созданный заказ")
                .isEqualTo(200);
        assertThat(readMap(byIdResponse).get("customerEmail"))
                .as("GET /api/orders/{id} должен вернуть заказ с ожидаемым email клиента")
                .isEqualTo("acceptance-buyer@example.com");

        MvcResult byEmailResponse = mvc.perform(get("/api/orders/by-email")
                .param("email", "acceptance-buyer@example.com"))
                .andReturn();

        assertThat(status(byEmailResponse))
                .as("GET /api/orders/by-email?email=... должен возвращать заказы клиента")
                .isEqualTo(200);
        assertThat(readList(byEmailResponse))
                .as("Поиск заказов по email должен вернуть созданный заказ")
                .anySatisfy(item -> assertThat(item)
                        .containsEntry("customerEmail", "acceptance-buyer@example.com"));
    }

    @Test
    void shouldRejectInactiveProductBeforeReservingStock() throws Exception {
        when(products.getProductById(1L)).thenReturn(new ProductDto(1L, "Lamp", BigDecimal.TEN, false));

        MvcResult response = postJson("/api/orders", new CreateOrderRequest(
                "Buyer", "inactive@example.com", List.of(new OrderItemRequest(1L, 1))));

        assertThat(status(response)).isEqualTo(422);
        assertThat(readMap(response)).containsEntry("message", "Товар с id=1 снят с продажи");
        verifyNoInteractions(inventory);
    }

    @Test
    void shouldReleaseFirstReservationAndNotSaveOrderWhenSecondProductIsOutOfStock() throws Exception {
        when(products.getProductById(1L)).thenReturn(new ProductDto(1L, "Lamp", BigDecimal.TEN, true));
        when(products.getProductById(2L)).thenReturn(new ProductDto(2L, "Plug", BigDecimal.TEN, true));
        when(inventory.reserve(argThat(reserve -> reserve != null && reserve.productId() == 1L)))
                .thenReturn(new ReserveResponse(true));
        when(inventory.reserve(argThat(reserve -> reserve != null && reserve.productId() == 2L)))
                .thenThrow(mock(FeignException.Conflict.class));

        MvcResult response = postJson("/api/orders", new CreateOrderRequest(
                "Buyer", "no-stock@example.com", List.of(new OrderItemRequest(1L, 1), new OrderItemRequest(2L, 1))));

        assertThat(status(response)).isEqualTo(422);
        ArgumentCaptor<ReleaseRequest> release = ArgumentCaptor.forClass(ReleaseRequest.class);
        verify(inventory).release(release.capture());
        assertThat(release.getValue().productId()).isEqualTo(1L);
        verify(inventory).reserve(new ReserveRequest(1L, 1, release.getValue().reservationId()));
        assertThat(readList(mvc.perform(get("/api/orders/by-email")
                .param("email", "no-stock@example.com")).andReturn())).isEmpty();
    }

    @Test
    void shouldSavePendingOrderAndCompensateWhenWarehouseIsUnavailable() throws Exception {
        when(products.getProductById(1L)).thenReturn(new ProductDto(1L, "Lamp", BigDecimal.TEN, true));
        when(products.getProductById(2L)).thenReturn(new ProductDto(2L, "Plug", BigDecimal.TEN, true));
        when(inventory.reserve(any())).thenAnswer(invocation -> {
            ReserveRequest reserve = invocation.getArgument(0);
            if (reserve.productId() == 2L) {
                throw new InventoryServiceUnavailableException(2L, new TimeoutException());
            }
            return new ReserveResponse(true);
        });

        MvcResult response = postJson("/api/orders", new CreateOrderRequest(
                "Buyer", "stock-unavailable@example.com",
                List.of(new OrderItemRequest(1L, 1), new OrderItemRequest(2L, 1))));

        assertThat(status(response)).isEqualTo(201);
        Map<String, Object> created = readMap(response);
        assertThat(created).containsEntry("status", "PENDING_CONFIRMATION");
        assertThat(asDecimal(created.get("totalPrice"))).isEqualByComparingTo("20");
        var calls = inOrder(inventory);
        ArgumentCaptor<ReserveRequest> reserves = ArgumentCaptor.forClass(ReserveRequest.class);
        calls.verify(inventory, times(2)).reserve(reserves.capture());
        for (ReserveRequest reserve : reserves.getAllValues().reversed()) {
            calls.verify(inventory).release(new ReleaseRequest(reserve.productId(), reserve.reservationId()));
        }
    }

    @Test
    void shouldStoreKnownAndUnverifiedItemsWhenCatalogIsPartiallyUnavailable() throws Exception {
        when(products.getProductById(1L)).thenReturn(new ProductDto(1L, "Lamp", BigDecimal.TEN, true));
        when(products.getProductById(2L)).thenThrow(new ProductServiceUnavailableException(2L, new TimeoutException()));

        MvcResult response = postJson("/api/orders", new CreateOrderRequest(
                "Buyer", "catalog-unavailable@example.com",
                List.of(new OrderItemRequest(1L, 1), new OrderItemRequest(2L, 3))));

        assertThat(status(response)).isEqualTo(201);
        Long orderId = asLong(readMap(response).get("id"));
        Map<String, Object> stored = readMap(mvc.perform(get("/api/orders/{id}", orderId)).andReturn());
        assertThat(stored).containsEntry("status", "PENDING_CONFIRMATION");
        assertThat((String) stored.get("statusDetails")).contains("ручная проверка");
        assertThat(asDecimal(stored.get("totalPrice"))).isEqualByComparingTo("10");
        List<Map<String, Object>> items = (List<Map<String, Object>>) stored.get("items");
        assertThat(items).hasSize(2);
        assertThat(items.getFirst()).containsEntry("productName", "Lamp");
        Map<String, Object> unverified = items.getLast();
        assertThat(unverified).containsEntry("productName", "Товар #2 (ожидает проверки)")
                .containsEntry("quantity", 3);
        assertThat(asLong(unverified.get("productId"))).isEqualTo(2L);
        assertThat(asDecimal(unverified.get("price"))).isEqualByComparingTo("0");
        verifyNoInteractions(inventory);
    }

    @Test
    void shouldRejectMissingProductEvenWhenAnotherCatalogCallFailed() throws Exception {
        when(products.getProductById(1L)).thenThrow(new ProductServiceUnavailableException(1L, new TimeoutException()));
        when(products.getProductById(2L)).thenThrow(mock(FeignException.NotFound.class));

        MvcResult response = postJson("/api/orders", new CreateOrderRequest(
                "Buyer", "missing-product@example.com",
                List.of(new OrderItemRequest(1L, 1), new OrderItemRequest(2L, 1))));

        assertThat(status(response)).isEqualTo(422);
        assertThat(readMap(response)).containsEntry("message", "Товар с id=2 не найден");
        assertThat(readList(mvc.perform(get("/api/orders/by-email")
                .param("email", "missing-product@example.com")).andReturn())).isEmpty();
        verifyNoInteractions(inventory);
    }

    @Test
    void shouldReturnBadRequestForInvalidOrderPayload() throws Exception {
        CreateOrderRequest invalidRequest = new CreateOrderRequest(
                "",
                "not-an-email",
                List.of()
        );

        MvcResult response = postJson("/api/orders", invalidRequest);

        assertThat(status(response))
                .as("POST /api/orders с невалидным телом запроса должен возвращать HTTP 400 Bad Request")
                .isEqualTo(400);
        assertThat(readMap(response))
                .as("Ответ ошибки должен содержать сообщение и детали валидации")
                .containsKeys("message", "validationErrors");
    }

    private MvcResult postJson(String url, Object body) throws Exception {
        return mvc.perform(post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
                .andReturn();
    }

    private static int status(MvcResult result) {
        return result.getResponse().getStatus();
    }

    private Map<String, Object> readMap(MvcResult result) throws Exception {
        return json.readValue(result.getResponse().getContentAsByteArray(), new TypeReference<>() {
        });
    }

    private List<Map<String, Object>> readList(MvcResult result) throws Exception {
        return json.readValue(result.getResponse().getContentAsByteArray(), new TypeReference<>() {
        });
    }

    private static Long asLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private static BigDecimal asDecimal(Object value) {
        return new BigDecimal(value.toString());
    }
}
