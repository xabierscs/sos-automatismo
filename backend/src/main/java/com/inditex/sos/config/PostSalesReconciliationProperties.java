package com.inditex.sos.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("sos.cuadre-postventa")
public class PostSalesReconciliationProperties {
    private String workflowUrl = "https://preowned.tools.inditex.com/retool/v1/workflows/1e1d047a-b204-4ac2-9019-770879c461d2/startTrigger";
    private String workflowApiKey = "";
    private int pageSize = 1000;
    private int concurrency = 8;

    public String getWorkflowUrl() { return workflowUrl; }
    public void setWorkflowUrl(String workflowUrl) { this.workflowUrl = workflowUrl; }
    public String getWorkflowApiKey() { return workflowApiKey; }
    public void setWorkflowApiKey(String workflowApiKey) { this.workflowApiKey = workflowApiKey; }
    public int getPageSize() { return pageSize; }
    public void setPageSize(int pageSize) { this.pageSize = pageSize; }
    public int getConcurrency() { return concurrency; }
    public void setConcurrency(int concurrency) { this.concurrency = concurrency; }
}
