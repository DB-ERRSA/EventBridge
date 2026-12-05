package com.eventbridge.velocity.web;

import com.google.gson.Gson;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import org.slf4j.Logger;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Outbound-only, authenticated publisher. No inbound proxy port or FTP work is needed. */
public final class WebsiteSync {
    private final ProxyServer proxy;
    private final Logger logger;
    private final URI endpoint;
    private final String secret;
    private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final Gson gson=new Gson();
    private final AtomicBoolean active=new AtomicBoolean(false);

    public WebsiteSync(ProxyServer proxy, Logger logger, String url, String secret){
        this.proxy=proxy;this.logger=logger;
        this.endpoint=URI.create(url);
        if(!"https".equalsIgnoreCase(endpoint.getScheme()) &&
                !("http".equalsIgnoreCase(endpoint.getScheme())&&"localhost".equalsIgnoreCase(endpoint.getHost())))
            throw new IllegalArgumentException("website-sync.url must use HTTPS (localhost HTTP is allowed for tests)");
        if(!"/api/bridge/eventbridge".equals(endpoint.getPath()))
            throw new IllegalArgumentException("website-sync.url must end in /api/bridge/eventbridge");
        if(secret.length()<24)throw new IllegalArgumentException("website-sync.secret must be at least 24 characters");
        this.secret=secret;
    }

    @SuppressWarnings("unchecked")
    public void publish(Map<String,Object> snapshot){
        if(!active.compareAndSet(false,true))return;
        try{
            List<Map<String,Object>> servers=(List<Map<String,Object>>)snapshot.get("servers");
            List<CompletableFuture<Void>> pings=new ArrayList<>();
            for(Map<String,Object> server:servers){
                String id=String.valueOf(server.get("id"));
                Optional<RegisteredServer> rs=proxy.getServer(id);
                if(rs.isEmpty()){server.put("online",false);continue;}
                pings.add(rs.get().ping().orTimeout(3,TimeUnit.SECONDS).handle((ping,error)->{
                    server.put("online",error==null&&ping!=null);
                    return (Void)null;
                }));
            }
            CompletableFuture.allOf(pings.toArray(CompletableFuture[]::new))
                    .orTimeout(5,TimeUnit.SECONDS).exceptionally(e->null)
                    .thenCompose(ignored->{
                        HttpRequest request=HttpRequest.newBuilder(endpoint)
                                .timeout(Duration.ofSeconds(10))
                                .header("Content-Type","application/json")
                                .header("x-eventbridge-sync-key",secret)
                                .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(snapshot)))
                                .build();
                        return client.sendAsync(request,HttpResponse.BodyHandlers.discarding());
                    }).whenComplete((result,error)->{
                        active.set(false);
                        if(error!=null)logger.warn("EventBridge website sync failed: {}",error.toString());
                        else if(result.statusCode()/100!=2)
                            logger.warn("EventBridge website sync returned HTTP {} (check URL/secret)",result.statusCode());
                    });
        }catch(Exception ex){active.set(false);logger.warn("EventBridge website sync error: {}",ex.toString());}
    }
}
