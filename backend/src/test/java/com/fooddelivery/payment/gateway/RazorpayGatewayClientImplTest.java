package com.fooddelivery.payment.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.config.RazorpayProperties;
import com.fooddelivery.exception.PaymentGatewayException;
import com.razorpay.Order;
import com.razorpay.OrderClient;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import java.nio.charset.StandardCharsets;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.codec.binary.Hex;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

class RazorpayGatewayClientImplTest {

    @Test
    void supportsNonPaymentStartupBlocksLiveKeysInTestModeAndVerifiesOfficialSignatures() throws Exception {
        RazorpayProperties unconfigured = new RazorpayProperties();
        unconfigured.validateIfExplicitlyEnabled();
        assertThat(unconfigured.isEffectiveEnabled()).isFalse();

        RazorpayProperties liveProps = new RazorpayProperties();
        liveProps.setEnabled(true);
        liveProps.setKeyId("rzp_live_1234567890");
        liveProps.setKeySecret("test_secret_123");
        liveProps.setWebhookSecret("whsec_test_123");
        assertThatThrownBy(liveProps::validateIfExplicitlyEnabled)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TEST MODE");

        RazorpayProperties validTestProps = testProperties();
        validTestProps.validateIfExplicitlyEnabled();
        RazorpayGatewayClientImpl client = new RazorpayGatewayClientImpl(validTestProps);

        String orderId = "order_TestOrder001";
        String paymentId = "pay_TestPay001";
        String validSignature = hmacSha256Hex(orderId + "|" + paymentId, validTestProps.getKeySecret());

        assertThat(client.verifyPaymentSignature(orderId, paymentId, validSignature)).isTrue();
        assertThat(client.verifyPaymentSignature(orderId, paymentId, "0000tampered0000")).isFalse();
        assertThat(client.verifyPaymentSignature(orderId, "pay_OTHER", validSignature)).isFalse();

        String rawWebhookBody = "{\"event\":\"payment.captured\",\n  \"payload\":{}}";
        String alteredWebhookBody = "{\"event\":\"payment.captured\",\"payload\":{}}";
        String validWebhookSig = hmacSha256Hex(rawWebhookBody, validTestProps.getWebhookSecret());

        assertThat(client.verifyWebhookSignature(rawWebhookBody, validWebhookSig)).isTrue();
        assertThat(client.verifyWebhookSignature(alteredWebhookBody, validWebhookSig)).isFalse();
        assertThat(client.verifyWebhookSignature(rawWebhookBody, "invalid-sig")).isFalse();
    }

    @Test
    void retriesTransientGatewayFailuresAndFailsFastOnBadRequest() throws Exception {
        RazorpayProperties props = testProperties();
        props.setMaxRetryAttempts(3);
        props.setRetryDelayMs(0L);

        OrderClient orderClient = mock(OrderClient.class);
        RazorpayClient mockSdkClient = mock(RazorpayClient.class);
        mockSdkClient.orders = orderClient;

        Order createdOrder = new Order(new JSONObject("""
                {
                  "id": "order_RetrySuccess",
                  "amount": 55000,
                  "currency": "INR",
                  "status": "created",
                  "receipt": "PAY-20261220-ABC123"
                }
                """));

        when(orderClient.create(any(JSONObject.class)))
                .thenThrow(new RazorpayException("503 Gateway Timeout"))
                .thenReturn(createdOrder);

        RazorpayGatewayClientImpl client = new RazorpayGatewayClientImpl(props) {
            @Override
            protected RazorpayClient createSdkClient() {
                return mockSdkClient;
            }
        };

        GatewayOrderResult result = client.createOrder(55000L, "INR", "PAY-20261220-ABC123", "ord-1");
        assertThat(result.razorpayOrderId()).isEqualTo("order_RetrySuccess");
        verify(orderClient, times(2)).create(any(JSONObject.class));

        when(orderClient.create(any(JSONObject.class)))
                .thenThrow(new RazorpayException("BAD_REQUEST_ERROR: invalid currency"));
        assertThatThrownBy(() -> client.createOrder(55000L, "INR", "PAY-20261220-FAIL", "ord-2"))
                .isInstanceOf(PaymentGatewayException.class);
        // Should fail fast without extra retries (total invocations = 2 + 1 = 3)
        verify(orderClient, times(3)).create(any(JSONObject.class));
    }

    private static RazorpayProperties testProperties() {
        RazorpayProperties props = new RazorpayProperties();
        props.setEnabled(true);
        props.setKeyId("rzp_test_CraveRoute123");
        props.setKeySecret("rzp_test_secret_abc123456");
        props.setWebhookSecret("whsec_craveroute_secret_987");
        props.setTestModeOnly(true);
        return props;
    }

    private static String hmacSha256Hex(String data, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        return new String(Hex.encodeHex(raw));
    }
}
