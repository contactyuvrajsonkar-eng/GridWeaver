# Windows development setup

## 1. Check the working branch

Open **Command Prompt (CMD)** in the GridWeaver project folder and run:

```cmd
git status --short --branch
git branch --show-current
git remote -v
```

For Yuvraj, the branch must be `YUVRAJ`, tracking `origin/YUVRAJ`. The remote is
`https://github.com/contactyuvrajsonkar-eng/GridWeaver.git`.
Copy only the commands inside the code block. In particular, the command is
`git branch --show-current` with **no full stop at the end**.

## 2. Use Java 21 in this terminal

The project requires JDK 21. A project-local OpenJDK archive can be extracted under
`.tools/jdk-21/`, leaving the archive's JDK directory intact:

```text
.tools/jdk-21/<jdk-directory>/bin/java.exe
.tools/jdk-21/<jdk-directory>/bin/javac.exe
.tools/jdk-21/<jdk-directory>/release
```

Download only an official Java 21 JDK archive and verify its SHA-256 before
extraction. The [Microsoft OpenJDK download page](https://learn.microsoft.com/en-us/java/openjdk/download)
publishes Windows ZIP archives and matching checksum files.
The local runtime is ignored by Git and must not be committed.

In CMD, activate the JDK using the `.cmd` helper:

```cmd
call scripts\use-java21.cmd
java -version
javac -version
mvn -version
```

`java` and `javac` must report version 21; Maven must also report Java 21.
The helper selects exactly one valid JDK 21 under `.tools/jdk-21/` and changes
`JAVA_HOME` and `PATH` only in the current CMD terminal. Run it again in a new
terminal. It does not change the registry or the machine-wide Java installation.
When another batch file uses the helper, it must use `call` as shown above.

This checkout has been verified with Microsoft OpenJDK/javac **21.0.13.1** and
Maven **3.9.16** running on that JDK. A compiled virtual-thread smoke check passed.

### PowerShell alternative

If your prompt starts with `PS`, dot-source the PowerShell helper instead:

```powershell
. .\scripts\use-java21.ps1
java -version
javac -version
mvn -version
```

The leading dot and space are required in PowerShell. Running a `.ps1` from CMD
does not activate Java in the caller's CMD process; use the `.cmd` helper there.
Neither helper changes execution policy or system settings.

## 3. Run the first local simulator

From the project folder in CMD:

```cmd
scripts\run-simulator.cmd
scripts\run-simulator.cmd --scenario normal
scripts\run-simulator.cmd --scenario storm
scripts\test-simulator.cmd
```

Without arguments, the run command prints both normal and storm events. Use
`--scenario normal`, `--scenario storm`, or `--scenario both` to select a scenario;
`--help` explains usage. Invalid options produce a nonzero exit code and an error
instead of event output.

Both wrappers locate the project from their own script location and select the
local JDK 21. The run wrapper compiles the simulator sources with `--release 21`
and runs the simulator without external runtime dependencies. It forwards
arguments unchanged and keeps standard output for JSONL events; compiler/runtime
failures go to standard error and return a nonzero exit code.

The test wrapper invokes Maven against `simulator/pom.xml` to run the JUnit tests.
Maven must be on PATH; the project's JUnit/Surefire test dependencies must be in
the local Maven cache or available from the configured repository. Neither local
command needs Docker or a running backend. Generated files stay under
`simulator/target/` and must not be committed.

The wrappers can also be invoked by their quoted absolute paths from another
working directory. In a batch file, use `call` so execution returns to that file.
In PowerShell, use `.\scripts\run-simulator.cmd` and
`.\scripts\test-simulator.cmd` from the project folder.

## 4. Infrastructure check when needed

```cmd
docker version
```

If the client works but the engine cannot be reached, start Docker Desktop before
running containers. The local Kafka stack is now available under `infra/` on
host port 19092. The first local simulator event does not depend on Docker.

## 5. Verify all local components

The simulator supports TCP, all three device types, normal/storm events and
persistent per-device sequences. The schema, fixtures and handoff are in
`contracts/`. Install the local validation dependency and verify both Java modules:

```cmd
python -m pip install -r requirements-dev.txt
scripts\test-all.cmd
scripts\run-load-test.cmd -Profile small
```

The PowerShell runners require PowerShell 7 (`pwsh.exe`) under its existing
policy. `scripts\use-pwsh.cmd` finds it on PATH or in its standard installation
directory. This checkout also has an ignored local path receipt for the bundled
runtime. If that runtime changes, reinstall/locate PowerShell 7 and update the
receipt; do not bypass script policy. Windows PowerShell 5.1 and PowerShell 7 are
different executables.

Follow `RUNBOOK.md` for measured load, concurrency, Kafka and actual team-backend
integration. Read `HARSH_OPEN_QUESTIONS_REPLY_2026-12-18.md` for the proposed
restart, regional-load, battery and audit decisions he has now accepted. The
latest `HARSH_SIMULATOR_HANDOFF.md` explains the 20-event sample and replay helper.
