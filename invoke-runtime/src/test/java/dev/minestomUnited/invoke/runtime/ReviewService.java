package dev.minestomUnited.invoke.runtime;

import dev.minestomUnited.invoke.InvokeService;
import org.jetbrains.annotations.Nullable;

@InvokeService
interface ReviewService {

    @Nullable
    String resolveReview(String reviewId, String personId);

    void pingReview(String reviewId, String personId);
}