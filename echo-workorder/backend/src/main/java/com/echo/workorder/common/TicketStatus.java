package com.echo.workorder.common;

public final class TicketStatus {
    public static final String PENDING_DISPATCH = "PENDING_DISPATCH";
    public static final String PROCESSING = "PROCESSING";
    public static final String PENDING_ACCEPTANCE = "PENDING_ACCEPTANCE";
    public static final String CLOSED = "CLOSED";
    /** 被调度员判定为重复报修，已并入更早的主工单；不参与在办量、闭环数与满意度。 */
    public static final String MERGED = "MERGED";

    private TicketStatus() {
    }
}
