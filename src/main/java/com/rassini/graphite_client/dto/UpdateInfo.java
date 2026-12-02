package com.rassini.graphite_client.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateInfo {

    private String partialUpdate;
    private String activityCode;

    /**
     * tcAction derivado de la misma decisión que activityCode:
     * Create -> SAVE, cualquier otro -> Modify. Evita reconsultar existsInQad.
     */
    public String resolveAction() {
        return com.rassini.graphite_client.service.xml.impl.util.XMLConstants.CREATE.equalsIgnoreCase(activityCode)
                ? com.rassini.graphite_client.service.xml.impl.util.XMLConstants.SAVE
                : com.rassini.graphite_client.service.xml.impl.util.XMLConstants.MODIFY;
    }

    public static UpdateInfo create() {
        return UpdateInfo.builder()
                .activityCode(com.rassini.graphite_client.service.xml.impl.util.XMLConstants.CREATE)
                .partialUpdate(com.rassini.graphite_client.service.xml.impl.util.XMLConstants.FALSE)
                .build();
    }

    public static UpdateInfo modify() {
        return UpdateInfo.builder()
                .activityCode(com.rassini.graphite_client.service.xml.impl.util.XMLConstants.MODIFY)
                .partialUpdate(com.rassini.graphite_client.service.xml.impl.util.XMLConstants.TRUE)
                .build();
    }

    public String legacyFileSuffix() {
        return com.rassini.graphite_client.service.xml.impl.util.XMLConstants.CREATE.equalsIgnoreCase(activityCode)
                ? "_C"
                : "_M";
    }

    public static String appendSuffixBeforeExtension(String fileName, String suffix) {
        if (fileName == null || suffix == null || suffix.isBlank()) {
            return fileName;
        }
        int dotIdx = fileName.lastIndexOf('.');
        if (dotIdx > 0) {
            return fileName.substring(0, dotIdx) + suffix + fileName.substring(dotIdx);
        }
        return fileName + suffix;
    }

}
