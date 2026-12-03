package com.gulfshore.pms.enums;

public enum TaskStatus {
    PENDING, IN_PROGRESS, DONE, INSPECTED;

    public boolean canMoveTo(TaskStatus next) {
        return next.ordinal() == this.ordinal() + 1;
    }
}
