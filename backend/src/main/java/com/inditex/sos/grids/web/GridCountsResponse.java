package com.inditex.sos.grids.web;

public record GridCountsResponse(long activeNotIndexed, long inactiveIndexed,
                                 long groupsWithoutActiveProducts) { }
