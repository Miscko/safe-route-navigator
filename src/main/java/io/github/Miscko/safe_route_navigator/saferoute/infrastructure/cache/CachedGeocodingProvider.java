package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Cache;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.GeocodingProvider;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;

/** GeocodingProvider-декоратор, який кешує лише непорожні незмінні результати. */
public final class CachedGeocodingProvider implements GeocodingProvider {

    private final GeocodingProvider delegate;
    private final Cache<GeocodingCacheKey, List<PlaceSuggestion>> cache;
    private final boolean enabled;
    private final ConcurrentHashMap<GeocodingCacheKey, CompletableFuture<List<PlaceSuggestion>>> inFlight =
            new ConcurrentHashMap<>();

    public CachedGeocodingProvider(
            GeocodingProvider delegate,
            Cache<GeocodingCacheKey, List<PlaceSuggestion>> cache,
            boolean enabled) {
        this.delegate = Objects.requireNonNull(delegate, "GeocodingProvider є обов'язковим");
        this.cache = Objects.requireNonNull(cache, "Geocoding cache є обов'язковим");
        this.enabled = enabled;
    }

    @Override
    public List<PlaceSuggestion> search(String query, int limit, String language) {
        if (query == null || language == null) {
            throw new IllegalArgumentException("Пошуковий текст і мова є обов'язковими");
        }
        if (!enabled) {
            return delegate.search(query, limit, language);
        }

        String normalizedQuery = query.trim().replaceAll("\\s+", " ");
        String normalizedLanguage = language.trim().toLowerCase(Locale.ROOT);
        GeocodingCacheKey key = new GeocodingCacheKey(normalizedQuery, limit, normalizedLanguage);
        List<PlaceSuggestion> cached = cache.getIfPresent(key);
        if (cached != null) {
            return cached;
        }

        CompletableFuture<List<PlaceSuggestion>> loading = new CompletableFuture<>();
        CompletableFuture<List<PlaceSuggestion>> existing = inFlight.putIfAbsent(key, loading);
        if (existing != null) {
            return await(existing);
        }

        try {
            cached = cache.getIfPresent(key);
            if (cached != null) {
                loading.complete(cached);
                return cached;
            }

            List<PlaceSuggestion> suggestions =
                    delegate.search(normalizedQuery, limit, normalizedLanguage);
            List<PlaceSuggestion> immutable = suggestions == null || suggestions.isEmpty()
                    ? suggestions
                    : List.copyOf(suggestions);
            if (immutable != null && !immutable.isEmpty()) {
                cache.put(key, immutable);
            }
            loading.complete(immutable);
            return immutable;
        } catch (RuntimeException | Error failure) {
            loading.completeExceptionally(failure);
            throw failure;
        } finally {
            inFlight.remove(key, loading);
        }
    }

    private List<PlaceSuggestion> await(CompletableFuture<List<PlaceSuggestion>> loading) {
        try {
            return loading.get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Перервано очікування запиту геокодування", exception);
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("Не вдалося виконати запит геокодування", cause);
        }
    }
}
