package io.github.brainage04.robobuddy.robot.work;

/** One job a companion in WORK mode can do. */
public abstract class WorkTask {
    protected final WorkContext context;

    protected WorkTask(final WorkContext context) {
        this.context = context;
    }

    /** Picks a target and starts walking. Returns false when there is nothing to do. */
    public abstract boolean start();

    /** Advances the job. Returns true when it is finished. */
    public abstract boolean tick();

    public void stop() {}
}
