package forms;

import play.data.validation.Constraints;

/**
 * Form backing the backup import page (issue #116). The uploaded file
 * itself is read from the multipart body; this form only carries the
 * page state, mirroring PesticideUploadForm.
 */
public class BackupImportForm {

    @Constraints.Required
    private String fileName;

    public BackupImportForm() {
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }
}
