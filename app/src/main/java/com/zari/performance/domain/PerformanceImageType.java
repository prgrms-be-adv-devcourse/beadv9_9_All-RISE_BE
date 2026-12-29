package com.zari.performance.domain;

/** 이미지 용도는 각 API에서 지정한다. 클라이언트가 소유자나 저장 경로를 선택할 수 없다. */
public enum PerformanceImageType {
    POSTER("seller-id");

    private final String ownerMetadataKey;

    PerformanceImageType(String ownerMetadataKey) {
        this.ownerMetadataKey = ownerMetadataKey;
    }

    public String ownerMetadataKey() {
        return ownerMetadataKey;
    }
}
