package com.aiinterview.backend.service;

import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class ValidationStatistics {
    public record Agreement(int n, Double pearson, Double spearman, Double meanAbsoluteError, Double kappa) {}

    public Agreement compare(double[] ai, double[] human) {
        int n = ai.length;
        if (n == 0) return new Agreement(0, null, null, null, null);
        double error = 0;
        int agreement = 0;
        int[] a = new int[3], h = new int[3];
        for (int i = 0; i < n; i++) {
            error += Math.abs(ai[i] - human[i]);
            int x = bin(ai[i]), y = bin(human[i]);
            a[x]++;
            h[y]++;
            if (x == y) agreement++;
        }
        double expected = 0;
        for (int i = 0; i < 3; i++) expected += (a[i] / (double) n) * (h[i] / (double) n);
        return new Agreement(n, pearson(ai, human), pearson(ranks(ai), ranks(human)), error / n,
                expected == 1 ? null : (agreement / (double) n - expected) / (1 - expected));
    }

    private int bin(double score) {
        return score < 10.0 / 3 ? 0 : score < 20.0 / 3 ? 1 : 2;
    }

    private Double pearson(double[] x, double[] y) {
        double meanX = Arrays.stream(x).average().orElseThrow();
        double meanY = Arrays.stream(y).average().orElseThrow();
        double xx = 0, yy = 0, xy = 0;
        for (int i = 0; i < x.length; i++) {
            double dx = x[i] - meanX, dy = y[i] - meanY;
            xx += dx * dx;
            yy += dy * dy;
            xy += dx * dy;
        }
        return xx == 0 || yy == 0 ? null : Math.max(-1, Math.min(1, xy / Math.sqrt(xx * yy)));
    }

    private double[] ranks(double[] scores) {
        Integer[] indices = new Integer[scores.length];
        Arrays.setAll(indices, i -> i);
        Arrays.sort(indices, Comparator.comparingDouble(i -> scores[i]));
        double[] ranks = new double[scores.length];
        for (int i = 0; i < indices.length;) {
            int end = i + 1;
            while (end < indices.length && scores[indices[i]] == scores[indices[end]]) end++;
            for (int j = i; j < end; j++) ranks[indices[j]] = (i + 1 + end) / 2.0;
            i = end;
        }
        return ranks;
    }
}
