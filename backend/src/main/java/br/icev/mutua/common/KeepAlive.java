package br.icev.mutua.common;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Mantém a API acordada no plano gratuito do Render, que desliga o serviço após ~15 minutos sem requisições.
 * A chamada vai para o endereço público, então passa pelo Render como uma requisição externa.
 * Fica desligado quando {@code mutua.keep-alive.url} está vazio (desenvolvimento, testes e outros provedores).
 */
@Component
public class KeepAlive {

    private static final Logger log = LoggerFactory.getLogger(KeepAlive.class);

    private final String url;
    private final RestClient http;

    public KeepAlive(@Value("${mutua.keep-alive.url:}") String baseUrl,
                     @Value("${server.servlet.context-path:}") String contextPath) {
        this.url = baseUrl.isBlank() ? "" : baseUrl.replaceAll("/+$", "") + contextPath + "/actuator/health";
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(10));
        fabrica.setReadTimeout(Duration.ofSeconds(30));
        this.http = RestClient.builder().requestFactory(fabrica).build();
        if (!url.isEmpty()) {
            log.info("Keep-alive ativo: {}", url);
        }
    }

    @Scheduled(initialDelayString = "${mutua.keep-alive.intervalo-ms}",
            fixedDelayString = "${mutua.keep-alive.intervalo-ms}")
    public void pingar() {
        if (url.isEmpty()) {
            return;
        }
        try {
            http.get().uri(url).retrieve().toBodilessEntity();
        } catch (RuntimeException e) {
            log.warn("Keep-alive falhou ao chamar {}: {}", url, e.getMessage());
        }
    }
}
