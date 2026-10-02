package com.inditex.sos.grids.web;

import com.inditex.sos.grids.domain.GridMarket;
import com.inditex.sos.grids.domain.GridTaskSession;
import java.util.List;

public record GridLogFileResponse(String id, String date, String session, String fileName,
                                  GridTaskSession.Operation operation, List<GridMarket> markets,
                                  List<GridTaskSession.LogEntry> logs) { }
