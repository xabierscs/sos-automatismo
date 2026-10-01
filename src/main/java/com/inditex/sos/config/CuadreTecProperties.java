package com.inditex.sos.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("sos.cuadre-tec")
public class CuadreTecProperties {
    private String tokenUrl = "https://login.microsoftonline.com/c8e8bdb6-8e7c-41d5-bc41-37fff3c33b75/oauth2/token";
    private String dataUrl = "https://datagravity-ecommerce-preowned.cloud.inditex.com/v2/data/cuadre-tec-orders/2";
    private String clientId = "";
    private String clientSecret = "";
    private String resource = "";
    private Duration requestTimeout = Duration.ofSeconds(30);
    private Duration healthInterval = Duration.ofSeconds(60);
    private String outputDir = "result/cuadre-tec";
    private String excelDir = "result/cuadre-tec/excel";
    private String databasePath = "result/cuadre-tec/workspace/cuadre-tec";
    private String workspaceDir = "result/cuadre-tec/workspaces";
    private String exportsDir = "result/cuadre-tec/workspaces";
    private String backupsDir = "result/cuadre-tec/workspaces/backups";
    private String tempDir = "result/cuadre-tec/workspaces/temp";
    private int schemaVersion = 1;
    private long maxImportSize = 50L * 1024 * 1024;

    public String getTokenUrl() { return tokenUrl; }
    public void setTokenUrl(String value) { tokenUrl = value; }
    public String getDataUrl() { return dataUrl; }
    public void setDataUrl(String value) { dataUrl = value; }
    public String getClientId() { return clientId; }
    public void setClientId(String value) { clientId = value; }
    public String getClientSecret() { return clientSecret; }
    public void setClientSecret(String value) { clientSecret = value; }
    public String getResource() { return resource; }
    public void setResource(String value) { resource = value; }
    public Duration getRequestTimeout() { return requestTimeout; }
    public void setRequestTimeout(Duration value) { requestTimeout = value; }
    public Duration getHealthInterval() { return healthInterval; }
    public void setHealthInterval(Duration value) { healthInterval = value; }
    public String getOutputDir() { return outputDir; }
    public void setOutputDir(String value) { outputDir = value; }
    public String getExcelDir() { return excelDir; }
    public void setExcelDir(String value) { excelDir = value; }
    public String getDatabasePath() { return databasePath; }
    public void setDatabasePath(String value) { databasePath = value; }
    public String getWorkspaceDir() { return workspaceDir; }
    public void setWorkspaceDir(String value) { workspaceDir = value; }
    public String getExportsDir() { return exportsDir; }
    public void setExportsDir(String value) { exportsDir = value; }
    public String getBackupsDir() { return backupsDir; }
    public void setBackupsDir(String value) { backupsDir = value; }
    public String getTempDir() { return tempDir; }
    public void setTempDir(String value) { tempDir = value; }
    public int getSchemaVersion() { return schemaVersion; }
    public void setSchemaVersion(int value) { schemaVersion = value; }
    public long getMaxImportSize() { return maxImportSize; }
    public void setMaxImportSize(long value) { maxImportSize = value; }
}
