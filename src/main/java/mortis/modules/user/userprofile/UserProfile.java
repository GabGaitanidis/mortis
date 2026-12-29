package mortis.modules.user.userprofile;

import java.util.*;

public class UserProfile {
    private static final int MAX_PROMPT_LENGTH = 4000;
    private Map<String, List<String>> fields = new LinkedHashMap<>();

    public Map<String, List<String>> getFields() {
        return fields;
    }

    public List<String> getField(String name) {
        String target = normalize(name);
        for (String key : fields.keySet()) {
            if (normalize(key).equals(target)) return fields.get(key);
        }
        return null;
    }

    public List<String> getOrCreateField(String name) {
        List<String> existing = getField(name);
        if (existing != null) return existing;
        List<String> created = new ArrayList<>();
        fields.put(name, created);
        return created;
    }

    private static String normalize(String name) {
        return name.trim().toLowerCase().replaceAll("[\\s_-]+", "");
    }

    public String toPromptString() {
        if (fields.isEmpty()) return "(nothing stored yet)";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, List<String>> e : fields.entrySet()) {
            if (sb.length() >= MAX_PROMPT_LENGTH) {
                sb.append("[Profile shortened for this request; edit profile.json to keep only useful facts.]\n");
                break;
            }
            if (sb.length() + e.getKey().length() + 2 > MAX_PROMPT_LENGTH) {
                sb.append("[Profile shortened for this request; edit profile.json to keep only useful facts.]\n");
                break;
            }
            sb.append(e.getKey()).append(":\n");
            for (String value : e.getValue()) {
                if (sb.length() + value.length() + 3 > MAX_PROMPT_LENGTH) {
                    sb.append("[Profile shortened for this request; edit profile.json to keep only useful facts.]\n");
                    break;
                }
                sb.append("- ").append(value).append("\n");
            }
            sb.append("\n");
        }
        return sb.toString();
    }
}