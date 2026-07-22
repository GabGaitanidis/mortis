package mortis.modules.question;

import mortis.core.Command;
import mortis.core.Module;
import mortis.speech.TtsBridge;

public class QuestionModule implements Module {
    @Override
    public String execute(Command command, TtsBridge ttsBridge) {
        Object answer = command.get("answer");
        Object question = command.get("question");

        if (answer != null) {
            return answer.toString();
        } else if (question != null) {
            return "I don't know the answer to: " + question.toString();
        } else {
            return "I cannot answer that question";
        }
    }


    @Override
    public String getName() {
        return "question";
    }

    @Override
    public String getDescription() {
        return """
                - question:
      - answer: return a single-element array with the final answer in params.answer. Do not add a separate top-level question field.
                """;
    }
    
    
}