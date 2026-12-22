import com.gridweaver.backend.telemetry.TelemetryEvent;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Yuvraj-owned read-only diagnostic against Harsh's actual compiled DTO/Jackson
 * dependencies. PARSED means only that the unmodified ParseDemo mapper bound
 * the payload; it does not mean schema validation or backend acceptance.
 *
 * Input: one UTF-8 JSON object per line: {"caseId":"...","payload":"JSON text"}.
 * Usage: java -cp <actual-backend-classpath-and-this-class> BackendTelemetryProbe [input.jsonl]
 */
public final class BackendTelemetryProbe {
    private static final int MAX_INPUT_LINE_BYTES = 65_536;

    /** Wrapper input, separate from the unchanged actual backend TelemetryEvent. */
    public record ProbeCase(String caseId, String payload) { }

    public static void main(String[] args) {
        if (args.length > 1) {
            System.err.println("Usage: BackendTelemetryProbe [input.jsonl]; otherwise read UTF-8 JSONL from stdin");
            System.exit(2);
        }
        // This is deliberately identical to ParseDemo: no feature/configuration changes.
        ObjectMapper mapper = new ObjectMapper();
        PrintWriter output = new PrintWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8), true);
        try (InputStream input = args.length == 0 ? System.in : Files.newInputStream(Path.of(args[0]))) {
            ByteArrayOutputStream line = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            boolean tooLong = false;
            long number = 1;
            int read;
            while ((read = input.read(buffer)) != -1) {
                for (int index = 0; index < read; index++) {
                    int next = buffer[index] & 0xff;
                    if (next == '\n') {
                        emit(mapper, output, line.toByteArray(), tooLong, number++);
                        line.reset();
                        tooLong = false;
                    } else if (line.size() < MAX_INPUT_LINE_BYTES + 1) {
                        line.write(next);
                    } else {
                        tooLong = true;
                    }
                }
            }
            if (line.size() != 0 || tooLong) emit(mapper, output, line.toByteArray(), tooLong, number);
            if (output.checkError()) throw new IOException("Could not write diagnostic JSONL to stdout");
        } catch (Exception error) {
            System.err.println("BackendTelemetryProbe failed: " + error.getClass().getName() + ": " + error.getMessage());
            System.exit(1);
        }
    }

    private static void emit(ObjectMapper mapper, PrintWriter output, byte[] bytes, boolean tooLong,
            long lineNumber) throws IOException {
        String caseId = "line-" + lineNumber;
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            int length = bytes.length;
            if (length > 0 && bytes[length - 1] == '\r') length--;
            if (tooLong || length > MAX_INPUT_LINE_BYTES) {
                throw new IllegalArgumentException("Input wrapper exceeds " + MAX_INPUT_LINE_BYTES + " UTF-8 bytes");
            }
            String wrapperJson = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes, 0, length)).toString();
            if (lineNumber == 1 && wrapperJson.startsWith("\uFEFF")) wrapperJson = wrapperJson.substring(1);
            ProbeCase probe = mapper.readValue(wrapperJson, ProbeCase.class);
            if (probe == null || probe.caseId() == null || probe.caseId().isBlank()) {
                throw new IllegalArgumentException("Wrapper must contain a nonblank caseId string");
            }
            caseId = probe.caseId();
            if (probe.payload() == null) throw new IllegalArgumentException("Wrapper must contain payload JSON as a string");
            TelemetryEvent event = mapper.readValue(probe.payload(), TelemetryEvent.class);
            result.put("caseId", caseId);
            result.put("status", "PARSED");
            result.put("parsed", event == null ? null : parsedFields(event));
        } catch (Exception error) {
            result.clear();
            result.put("caseId", caseId);
            result.put("status", "ERROR");
            result.put("errorClass", error.getClass().getName());
            result.put("errorMessage", error.getMessage());
        }
        output.println(mapper.writeValueAsString(result));
        if (output.checkError()) throw new IOException("Could not write diagnostic result for " + caseId);
    }

    private static Map<String, Object> parsedFields(TelemetryEvent event) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("deviceId", event.deviceId());
        fields.put("eventId", event.eventId());
        fields.put("observedAt", event.observedAt());
        fields.put("deviceType", event.deviceType());
        fields.put("schemaVersion", event.schemaVersion());
        fields.put("regionId", event.regionId());
        fields.put("sequence", event.sequence());
        fields.put("fault", event.fault());
        fields.put("generationKw", event.generationKw());
        fields.put("demandKw", event.demandKw());
        fields.put("batterySocPct", event.batterySocPct());
        fields.put("batteryPowerKw", event.batteryPowerKw());
        return fields;
    }
}
