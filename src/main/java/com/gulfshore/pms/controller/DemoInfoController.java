package com.gulfshore.pms.controller;

import com.gulfshore.pms.config.demo.DemoReset;
import com.gulfshore.pms.dto.response.DemoInfoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "Demo")
public class DemoInfoController {

    /** Present only with the demo profile. */
    private final ObjectProvider<DemoReset> demoReset;

    @GetMapping("/api/v1/public/demo-info")
    @Operation(summary = "Whether this is the public demo, and when its data is reset", security = {})
    public DemoInfoResponse info() {
        DemoReset reset = demoReset.getIfAvailable();
        return reset == null ? new DemoInfoResponse(false, null) : new DemoInfoResponse(true, reset.nextResetAt());
    }
}
