package pe.edu.upeu.megafarma.security;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class CorreoResend {
    private static final Logger log = LoggerFactory.getLogger(CorreoResend.class);

    private final RestClient cliente;
    private final String clave;
    private final String remitente;

    public CorreoResend(
            @Value("${RESEND_API_KEY:}") String clave,
            @Value("${MEGAFARMA_RESEND_REMITENTE:MegaFarma <onboarding@resend.dev>}") String remitente) {
        this.clave = clave;
        this.remitente = remitente;

        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
        var solicitudes = new JdkClientHttpRequestFactory(http);
        solicitudes.setReadTimeout(Duration.ofSeconds(5));
        this.cliente = RestClient.builder().requestFactory(solicitudes).baseUrl("https://api.resend.com").build();
    }

    public boolean habilitado() {
        return !clave.isBlank();
    }

    public boolean enviar(String destino, String asunto, String texto) {
        if (destino.isBlank() || remitente.isBlank()) return false;
        try {
            var respuesta = cliente.post().uri("/emails")
                    .headers(cabeceras -> cabeceras.setBearerAuth(clave))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("from", remitente, "to", List.of(destino), "subject", asunto, "text", texto))
                    .retrieve()
                    .toBodilessEntity();
            return respuesta.getStatusCode().is2xxSuccessful();
        } catch (RestClientResponseException e) {
            log.warn("Resend rechazó el correo de verificación (HTTP {})", e.getStatusCode().value());
            return false;
        } catch (RestClientException e) {
            log.warn("No se pudo conectar a Resend para enviar el correo de verificación");
            return false;
        }
    }
}
