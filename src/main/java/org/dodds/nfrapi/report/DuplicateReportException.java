package org.dodds.nfrapi.report;

import org.dodds.nfrapi.common.ConflictException;

public class DuplicateReportException extends ConflictException {
    public DuplicateReportException() {
        super("Duplicate report name already exists.");
    }
}
