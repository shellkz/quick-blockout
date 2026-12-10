package quick.blockout.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;

/** Builds the built-in example models; what they are is up to the {@link Demo} given. */
public final class DemoCommand implements Command {

    /** Writes the example models into a folder. */
    @FunctionalInterface
    public interface Demo {
        void run(Path outDir, PrintStream out) throws IOException;
    }

    private final Demo demo;

    public DemoCommand(Demo demo) {
        this.demo = demo;
    }

    @Override
    public String name() {
        return "demo";
    }

    @Override
    public String arguments() {
        return "[out-dir]";
    }

    @Override
    public String summary() {
        return "build the built-in example models (default dir: out)";
    }

    @Override
    public void run(List<String> args, PrintStream out) throws IOException {
        List<String> rest = Arguments.parse(args, options()).positionals();
        if (rest.size() > 1) {
            throw new UsageException("expected at most one argument, got " + rest.size());
        }
        demo.run(Path.of(rest.isEmpty() ? "out" : rest.get(0)), out);
    }
}
