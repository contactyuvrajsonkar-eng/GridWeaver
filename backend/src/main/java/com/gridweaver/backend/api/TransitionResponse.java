package com.gridweaver.backend.api;
import java.util.List;
import com.gridweaver.backend.battery.TransitionRecord;
public record TransitionResponse(List<TransitionRecord> records, Long nextCursor) {

}
