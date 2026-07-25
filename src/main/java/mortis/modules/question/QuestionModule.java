package mortis.modules.question;

import mortis.ai.GroqClient;
import mortis.core.Command;
import mortis.core.Module;
import mortis.speech.TtsBridge;

public class QuestionModule implements Module {

    private final GroqClient client;

    public QuestionModule(GroqClient client) {
        this.client = client;
    }

    @Override
    public String execute(Command command, TtsBridge ttsBridge) throws Exception {
        Object answer = command.get("answer");
        Object question = command.get("question");

        if (answer != null) {
            return answer.toString();
        }

        if (question != null) {
            return client.ask(
                "Answer this briefly and directly, using only the information given: \""
                + question.toString() + "\""
            );
        }

        return "I cannot answer that question";
    }

    @Override
    public String getName() {
        return "question";
    }

    @Override
    public String getDescription() {
        return """
            question
            - If you already know the answer (general knowledge), put it
              directly in params.answer.
            - If the answer depends on data resolved at execution time
              (e.g. it references $result[...] placeholders), put the
              question text in params.question instead and leave answer
              unset — it will be reasoned over once the data is resolved.
            """;
    }
}