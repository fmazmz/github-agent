package org.fmazmz.githubagent.mcp;

public class McpException extends RuntimeException {

    private final String category;

    public McpException(String category, String message) {
        super(message);
        this.category = category;
    }

    public String category() {
        return category;
    }
}
