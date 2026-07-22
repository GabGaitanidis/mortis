package mortis.user;

import java.util.List;

public class ProfileUpdate {
    public boolean changed;
    public List<Op> updates;

    public static class Op {
        public String field;      
        public String operation; 
        public String value;
    }
}