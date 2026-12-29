package mortis.modules.question;

import mortis.ai.GroqClient;
import mortis.core.Command;
import mortis.core.Module;
import mortis.speech.SpeechOutput;

public class QuestionModule implements Module {

    private final GroqClient client;

    public QuestionModule(GroqClient client) {
        this.client = client;
    }

    @Override
    public String execute(Command command, SpeechOutput speechOutput) throws Exception {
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
            - answer: Answer a general-knowledge question.
              Put a known answer in params.answer. If it depends on an earlier
              command result, put the question in params.question instead.
            """;
    }
}