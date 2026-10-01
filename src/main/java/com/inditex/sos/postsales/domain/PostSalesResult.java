package com.inditex.sos.postsales.domain;

import java.nio.file.Path;

public record PostSalesResult(String id, String name, Path path, long rows, long totalSql, long totalMongo,
        long matched, long onlySql, long onlyMongo, long review, double matchPercentage) {
    public PostSalesResult {
        path = path.toAbsolutePath().normalize();
    }
}
