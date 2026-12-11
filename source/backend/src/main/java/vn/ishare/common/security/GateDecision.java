package vn.ishare.common.security;

import java.util.Map;
import java.util.List;

/** Technical result; Common deliberately has no dependency on User DTOs. */
public record GateDecision(boolean allowed, int status, Map<String, Object> data, List<String> authorities) {
    public GateDecision(boolean allowed,int status,Map<String,Object> data) { this(allowed,status,data,List.of()); }
    public GateDecision {
        data = Map.copyOf(data);
        authorities=List.copyOf(authorities);
        if (allowed ? status != 200 : status != 401 && status != 403 && status != 503)
            throw new IllegalArgumentException("Invalid gate status");
    }
}
