package com.cashnest.ai.client;

/** AI에 보내는 이미지 한 장. */
public record AiImage(byte[] bytes, String mimeType) {
}
