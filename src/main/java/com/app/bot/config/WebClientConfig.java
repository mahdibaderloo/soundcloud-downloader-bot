package com.app.bot.config;

import io.netty.channel.ChannelOption;
import io.netty.handler.ssl.SslHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;
import reactor.netty.transport.ProxyProvider;

import java.util.concurrent.TimeUnit;

@Configuration
public class WebClientConfig {

    @Bean
    public WebClient.Builder webClientBuilder(
            @Value("${telegram.proxy.enabled:false}") boolean proxyEnabled,
            @Value("${telegram.proxy.host:127.0.0.1}") String proxyHost,
            @Value("${telegram.proxy.port:10808}") int proxyPort,
            @Value("${telegram.proxy.type:SOCKS5}") String proxyType) {

        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 15000)
                .doOnChannelInit((connectionObserver, channel, remoteAddress) ->
                        channel.pipeline().addFirst("sslHandshakeTimeoutSetter",
                                new io.netty.channel.ChannelInboundHandlerAdapter() {
                                    @Override
                                    public void handlerAdded(io.netty.channel.ChannelHandlerContext ctx) {
                                        SslHandler sslHandler = ctx.pipeline().get(SslHandler.class);
                                        if (sslHandler != null) {
                                            sslHandler.setHandshakeTimeout(25000, TimeUnit.MILLISECONDS);
                                        }
                                        ctx.pipeline().remove(this);
                                    }
                                }));

        if (proxyEnabled) {
            ProxyProvider.Proxy resolvedType = "HTTP".equalsIgnoreCase(proxyType)
                    ? ProxyProvider.Proxy.HTTP
                    : ProxyProvider.Proxy.SOCKS5;

            httpClient = httpClient.proxy(proxy -> proxy
                    .type(resolvedType)
                    .host(proxyHost)
                    .port(proxyPort));
        }

        return WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(httpClient));
    }
}