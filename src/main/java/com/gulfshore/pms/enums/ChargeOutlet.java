package com.gulfshore.pms.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ChargeOutlet {
    ROOM(true), ROOM_SERVICE(true), RESTAURANT(true), SPA(true), MINIBAR(true), PENALTY(false), OTHER(true);

    private final boolean taxable;
}
