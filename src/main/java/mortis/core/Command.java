package mortis.core;

import java.util.Map;
import java.util.HashMap;

public class Command {

    private String activityName;
    private String module;
    private String action;
    private Map<String, Object> params;

    public Command(String activityName, String module, String action, Map<String, Object> params) {
        this.activityName = activityName;
        this.module = module;
        this.action = action;
        this.params = new HashMap<>(params);
    }

    public String getActivityName() {
        return activityName;
    }

    public String getModule() {
        return module;
    }

    public String getAction() {
        return action;
    }

    public Map<String, Object> getParams() {
        return params;
    }

    public Object get(String key) {
        return params.get(key);
    }
}