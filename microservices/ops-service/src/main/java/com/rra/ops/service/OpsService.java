package com.rra.ops.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.netflix.appinfo.InstanceInfo;
import com.netflix.discovery.EurekaClient;
import org.springframework.stereotype.Service;

@Service
public class OpsService {

    private final EurekaClient eurekaClient;

    public OpsService(EurekaClient eurekaClient) {
        this.eurekaClient = eurekaClient;
    }

    public List<Map<String, Object>> serviceRegistry() {
        List<Map<String, Object>> services = new ArrayList<>();
        eurekaClient.getApplications().getRegisteredApplications().forEach(app -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("name", app.getName());
            List<Map<String, Object>> instances = new ArrayList<>();
            app.getInstances().forEach(inst -> {
                Map<String, Object> instMap = new LinkedHashMap<>();
                instMap.put("instanceId", inst.getInstanceId());
                instMap.put("host", inst.getHostName());
                instMap.put("port", inst.getPort());
                instMap.put("status", inst.getStatus().name());
                instances.add(instMap);
            });
            entry.put("instances", instances);
            services.add(entry);
        });
        services.sort((a, b) -> a.get("name").toString().compareTo(b.get("name").toString()));
        return services;
    }

    public Map<String, Object> platformHealth() {
        Map<String, Object> health = new LinkedHashMap<>();
        List<Map<String, Object>> registry = serviceRegistry();

        long up = 0;
        long total = 0;
        for (Map<String, Object> svc : registry) {
            List<?> instances = (List<?>) svc.get("instances");
            for (Object o : instances) {
                Map<?, ?> inst = (Map<?, ?>) o;
                total++;
                if ("UP".equals(String.valueOf(inst.get("status")))) up++;
            }
        }

        health.put("status", up == total && total > 0 ? "UP" : "DEGRADED");
        health.put("eureka", eurekaClient.getEurekaClientConfig().toString() != null ? "UP" : "DOWN");
        health.put("servicesUp", up);
        health.put("servicesTotal", total);
        health.put("services", registry);
        return health;
    }
}