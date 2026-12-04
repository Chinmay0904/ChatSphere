package com.chatsphere.realtime;

import com.chatsphere.common.ApiPaths;
import com.chatsphere.config.CorsProperties;
import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;
import org.springframework.web.socket.server.support.HttpSessionHandshakeInterceptor;

/**
 * Native WebSocket + STOMP, no SockJS fallback. The browser connects with the existing
 * HttpOnly session cookie; no token is passed through JavaScript.
 */
@Configuration
@EnableWebSocketMessageBroker
@EnableScheduling
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final CorsProperties corsProperties;
    private final StompAuthChannelInterceptor authInterceptor;

    public WebSocketConfig(CorsProperties corsProperties,
                           StompAuthChannelInterceptor authInterceptor) {
        this.corsProperties = corsProperties;
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        List<String> origins = corsProperties.getAllowedOrigins();
        String[] patterns = origins == null
                ? new String[0]
                : origins.stream().filter(origin -> origin != null && !origin.isBlank()).toArray(String[]::new);
        if (patterns.length == 0) {
            // A hosted deploy can resolve the origin list to nothing before its first sync;
            // an empty pattern list would otherwise reject every handshake.
            patterns = new String[]{"*"};
        }

        registry.addEndpoint(ApiPaths.WEBSOCKET)
                .setAllowedOriginPatterns(patterns)
                .addInterceptors(new HttpSessionHandshakeInterceptor())
                .setHandshakeHandler(new SecurityContextHandshakeHandler());
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.setMessageSizeLimit(64 * 1024)
                .setSendBufferSizeLimit(512 * 1024)
                .setSendTimeLimit(20_000);
    }
}
