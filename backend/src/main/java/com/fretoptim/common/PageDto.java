package com.fretoptim.common;

import java.util.List;

/** Page de résultats : { items, total, page, size } (CONCEPTION.md, section 8). */
public record PageDto<T>(List<T> items, long total, int page, int size) {

    public static final int TAILLE_MAX = 100;

    /** Numéro de page borné (≥ 0). */
    public static int page(int page) {
        return Math.max(page, 0);
    }

    /** Taille de page bornée entre 1 et {@link #TAILLE_MAX}. */
    public static int size(int size) {
        return Math.min(Math.max(size, 1), TAILLE_MAX);
    }
}
