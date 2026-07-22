package mortis.user;

import java.util.ArrayList;
import java.util.List;

public class UserProfile {
    private String name;
    private List<String> interests = new ArrayList<>();
    private List<String> currentProjects = new ArrayList<>();
    private List<String> completedProjects = new ArrayList<>();
    private List<String> goals = new ArrayList<>();
    private List<String> preferences = new ArrayList<>();

    public String toPromptString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Name: ").append(name).append("\n\n");
        sb.append("Current projects:\n");
        currentProjects.forEach(p -> sb.append("- ").append(p).append("\n"));
        sb.append("\nCompleted projects:\n");
        completedProjects.forEach(p -> sb.append("- ").append(p).append("\n"));
        sb.append("\nGoals:\n");
        goals.forEach(g -> sb.append("- ").append(g).append("\n"));
        sb.append("\nInterests:\n");
        interests.forEach(i -> sb.append("- ").append(i).append("\n"));
        sb.append("\nPreferences:\n");
        preferences.forEach(p -> sb.append("- ").append(p).append("\n"));
        return sb.toString();
    }

    public List<String> getInterests() { 
        return interests; 
    }
    public List<String> getCurrentProjects() { 
        return currentProjects; 
    }
    public List<String> getCompletedProjects() { 
        return completedProjects; 
    }
    public List<String> getGoals() {
         return goals; 
        }
    public List<String> getPreferences() {
        
        return preferences; }
}
