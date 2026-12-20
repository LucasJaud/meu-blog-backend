package com.pedro.lucas.blog_api.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.pedro.lucas.blog_api.config.RateLimitProperties;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import org.springframework.stereotype.Service;

import java.time.Duration;


@Service
public class RateLimitService {

    private final RateLimitProperties properties;

    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
            .maximumSize(100_000)
            .expireAfterAccess(Duration.ofMinutes(20))
            .build();

   public RateLimitService(RateLimitProperties rateLimitProperties) {
       this.properties = rateLimitProperties;
   }

   public ConsumptionProbe tryConsume(String clientId, boolean auth){

       var policy = auth ? properties.auth() : properties.application();

       String bucketKey = (auth ? "auth:" : "application:") + clientId;

       Bucket bucket = buckets.get(bucketKey, ignored -> buildBucket(policy));
       return bucket.tryConsumeAndReturnRemaining(1);
   }

   private Bucket buildBucket(RateLimitProperties.Policy policy){
       return Bucket.builder().addLimit(limit ->
               limit
                       .capacity(policy.capacity())
                       .refillIntervally(policy.capacity(),
                               Duration.ofMinutes(policy.durationRefill()))
       ).build();
   }

}
