package org.dodds.nfrapi.report;

import org.dodds.nfrapi.common.NotFoundException;

public class ReportNotFoundException extends NotFoundException {
    public ReportNotFoundException() {
        super("Report not found.");
    }
}
