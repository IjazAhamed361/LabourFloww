package com.example.demo.attendance;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Redis-backed view of who is currently clocked in, kept separate from the DB so the
 * supervisor's "/active" read is a fast cache hit.
 *
 * Layout:
 *   active_worker:{id}  -> ActiveWorkerDTO, with a 16h TTL
 *   active_worker_ids   -> a set of the currently-active worker ids (index for listing)
 *
 * The TTL lives on each per-worker key (Redis can't expire individual fields of a hash),
 * so a missed clock-out auto-expires after 16h. When listing, an id that is in the set but
 * whose key has expired is treated as a stale/missed clock-out: it's flagged and cleaned up.
 *
 * Every call degrades gracefully — if Redis is down, reads return empty and writes are
 * skipped (the DB remains the source of truth for clock state).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ActiveWorkerCache {

    private static final String KEY_PREFIX = "active_worker:";
    private static final String ID_SET = "active_worker_ids";
    private static final Duration SHIFT_TTL = Duration.ofHours(16);

    private final RedisTemplate<String, Object> redisTemplate;

    private static String key(Long workerId) {
        return KEY_PREFIX + workerId;
    }

    /** True only if the worker has a non-expired active entry. */
    public boolean isActive(Long workerId) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(key(workerId)));
        } catch (Exception e) {
            log.warn("Redis isActive check failed for worker {}: {}", workerId, e.getMessage());
            return false;
        }
    }

    public void add(ActiveWorkerDTO dto) {
        try {
            redisTemplate.opsForValue().set(key(dto.getWorkerId()), dto, SHIFT_TTL);
            redisTemplate.opsForSet().add(ID_SET, dto.getWorkerId().toString());
        } catch (Exception e) {
            log.warn("Redis add failed for worker {}: {}", dto.getWorkerId(), e.getMessage());
        }
    }

    public void remove(Long workerId) {
        try {
            redisTemplate.delete(key(workerId));
            redisTemplate.opsForSet().remove(ID_SET, workerId.toString());
        } catch (Exception e) {
            log.warn("Redis remove failed for worker {}: {}", workerId, e.getMessage());
        }
    }

    /** All active workers; expired-but-indexed ids are flagged as missed clock-outs and cleaned. */
    public List<ActiveWorkerDTO> findAll() {
        try {
            Set<Object> ids = redisTemplate.opsForSet().members(ID_SET);
            if (ids == null || ids.isEmpty()) {
                return Collections.emptyList();
            }
            List<ActiveWorkerDTO> active = new ArrayList<>();
            for (Object id : ids) {
                Object raw = redisTemplate.opsForValue().get(KEY_PREFIX + id);
                if (raw instanceof ActiveWorkerDTO dto) {
                    active.add(dto);
                } else {
                    // Key expired but id still indexed -> clock-out was missed; flag and clean up.
                    log.warn("Worker {} entry expired without clock-out (>16h). Flagging for review.", id);
                    redisTemplate.opsForSet().remove(ID_SET, id);
                }
            }
            return active;
        } catch (Exception e) {
            log.warn("Redis findAll unavailable: {}. Returning empty list.", e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * Cache invalidation: when a worker's profile changes, refresh the name on any live
     * active entry so the supervisor view isn't stale. Preserves the remaining TTL.
     */
    public void refreshWorkerName(Long workerId, String newName) {
        try {
            Object raw = redisTemplate.opsForValue().get(key(workerId));
            if (raw instanceof ActiveWorkerDTO dto) {
                dto.setWorkerName(newName);
                Long ttl = redisTemplate.getExpire(key(workerId), TimeUnit.SECONDS);
                if (ttl != null && ttl > 0) {
                    redisTemplate.opsForValue().set(key(workerId), dto, Duration.ofSeconds(ttl));
                } else {
                    redisTemplate.opsForValue().set(key(workerId), dto, SHIFT_TTL);
                }
            }
        } catch (Exception e) {
            log.warn("Redis refresh failed for worker {}: {}", workerId, e.getMessage());
        }
    }
}
