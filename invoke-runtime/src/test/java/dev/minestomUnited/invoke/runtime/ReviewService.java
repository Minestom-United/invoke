package dev.minestomUnited.invoke.runtime;

import dev.minestomUnited.invoke.InvokeService;

@InvokeService
interface ReviewService {

    String resolveReview(String reviewId, String personId);

    void pingReview(String reviewId, String personId);
}