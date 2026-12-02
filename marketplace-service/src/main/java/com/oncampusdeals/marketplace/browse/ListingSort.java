package com.oncampusdeals.marketplace.browse;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import com.oncampusdeals.marketplace.common.ApiException;

public enum ListingSort {
    NEWEST("newest", Sort.by(Sort.Direction.DESC, "createdAt")),
    PRICE_ASC("price_asc", Sort.by(Sort.Direction.ASC, "price").and(Sort.by(Sort.Direction.DESC, "createdAt"))),
    PRICE_DESC("price_desc", Sort.by(Sort.Direction.DESC, "price").and(Sort.by(Sort.Direction.DESC, "createdAt")));

    private final String param;
    private final Sort sort;

    ListingSort(String param, Sort sort) {
        this.param = param;
        this.sort = sort;
    }

    public Sort toSort() {
        return sort;
    }

    /** The value of the ?sort= parameter. Missing means newest first. */
    public static ListingSort fromParam(String value) {
        if (value == null || value.isBlank()) {
            return NEWEST;
        }
        for (ListingSort candidate : values()) {
            if (candidate.param.equalsIgnoreCase(value.trim())) {
                return candidate;
            }
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SORT",
                "sort must be one of: newest, price_asc, price_desc");
    }
}
