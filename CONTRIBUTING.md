# Contributing

## Android cheat-sheet

### Log (de)obfuscation

Crash logs are obfuscated on release APK's. Final users are provided with a
gracious crash landing page (sad puppy) to share the logs:

[Example Picture]

The following command uses `mappings.txt` to return de-obfuscated logs:

> [!IMPORTANT]
> To generate a mapping file, you must build a release apk under its respective git tag.
>
> In other words, each release has a unique mapping.txt

```bash
$ANDROID_HOME/cmdline-tools/latest/bin/retrace app/build/outputs/mapping/tempusRelease/mapping.txt stack_error_transcript.txt 
```

The tools may be elsewhere, depending on which version of android studio. I found my `retrace` here:
```bash
$ANDROID_HOME/cmdline-tools/tools/bin/retrace
```

Now the final users don't need to install debug apk's to generate readable logs.

## GitHub cheat-sheet

> [!NOTE]
> Source: https://stackoverflow.com/a/30584951

Forking allows to have a copy of the repo and submit new PR's, however
to review existent PR's we have to pull them locally.

To ease that chore, add upstream as a new remote:

```bash
git remote add upstream git@github.com:eddyizm/tempus.git
```

Then pull the PR from it into a local branch:
```bash
git fetch upstream pull/$ID/head:pr-$ID
```

Now you can checkout to the PR locally:
```bash
git checkout pr-$ID
```


## PR submission guidelines

This is a small step-by-step about how to submit contributions to the repository in the form of PR's. It is a very simple set of rules that you've most likely stumbled across if you are a contributor or read other people contributions on open source programs.

If you have had your PR's accepted in the past you'll be fine. If you rely on an LLM to submit contributions, be wary that it will skip and ignore most of this process and that you'll have to do manual steps to follow the rules.

#### 1. Use the app

This is by far the most ignored rule on most PR's rejected here, but we've been on this situation so many times that we will have to state the obvious as an actual rule. **Start by using the app**.

Nobody magically finds out that line 764 on file `/some/very/deep/and/intricate/path` is calling `myMethodLetterA()` instead of `myMethodLetterB` and calls it eureka.

#### 2. Check the issue tracker

After you used the app you'll notice something feels off. Perhaps a button doesn't work or you expect something to behave differently. Most of the time you'll be right on this, Android apps follow a pattern of behavior and you'll notice right away when this is not followed. This branches in two ways:

* There's a bug. The app is actually broken and you managed to trigger the bug.
* There's a lack of functionality. The app doesn't provide something you've seen in another app. You know it can be done.

The first thing you have to think about is that you may not be the first one noticing this. The issue tracker is where all of these discoveries are centralized and discussed. Someone may have brought the topic before, and even a dev may have stepped in and explained why it is the way it is.

If you were actually the first one noticing it, open an issue. We have templates for each common scenario. Templates standardize people's experiences in a set of sections we can easily review without burning out each party with follow-up questions.

It is important to have your contribution backed by an issue, even if you plan on opening the PR yourself, because we might mark it as `won't fix` and not make it eligible for completion. There's also a chance that you'll be requested to split your issue in separated ones to keep the scope small and the diff legible.

It is really hard to one-shot the process and use the PR comment as an issue (problem+solution in one go), you must really nail it on the problem and that requires to be either a die hard contributor or a diehard user. You still can't break rule 1. It's all about experience, gut feeling and risking that your hard work gets rejected.

The safe path is using the issue tracker, we're always open to discuss changes on the app.

#### 3. Fork & Branch

This is obvious, or else you wouldn't be able to open a PR in the first place, but for the love of Zeus don't make this your first step!

Even if you already have the repository forked, this is not by any means the step 1.

If this is your first step, your PR will be rejected as you are looking for a problem while writing a solution.

#### 4. Type what you did with a keyboard

Q: *But with what else could I write it with?* 

A: An LLM.

If you ask an LLM to do a summary of what you did, it will give you a summary of what you just did. You moved around some functions, created some files and added some comments. If you left the PR comment blank instead it would have the same effect on the review process: rejected for explaining nothing.

Now if you let an LLM do a summary of what you *tried* to do, that is different. You'll be using the LLM to proxy what you typed in your own words. We want explanations, to hear the reasons or limitations of your solution. Your PR will be linked on the changelog and that explanation will reach the user base for them to check what was the idea behind it.

You'll notice that it is really inhuman to write by hand *"when `methodByGone()` has reached `topLimit` under the `myFavFile.kt` it while-loops on the `stretcherFork` on a race condition metastasis..."* There's a tab called **Files changed** on the PR, we can check this ourselves as a diff with the full context of the file.

If you try to circumvent this by writing the line-by-line explanation on the issue, it will get closed. We've been flexible about this rule, however it has been incredibly abused as we are expected to guess and find out for ourselves. We do PR reviewing, not guesswork.

---

If you don't rely on LLM's to submit contributions, you'll notice this rule set is intuitive and you are most likely following it without noticing. We all learnt by trial and error, we just don't want to allow people to take shortcuts that offload all the responsibility to the project maintainers.

## Code style guidelines

We've received excellent LLM assisted PRs where contributors did their best to engineer a careful solution while keeping it focused and relevant to the project's goals. These guidelines are here so you can check your own code for the habits LLMs bring in, which saves both sides a lot of back and forth in review.

**PRs that ignore these guidelines will be rejected**, because they take a big portion of time to review.

#### 1. Comments

**Don't explain a line whose code already explains it.**

<img width="100" alt="A stop sign with a second sign under it that says this is a stop sign" src="https://github.com/user-attachments/assets/12a32799-4264-4ebf-b05e-ab67698019a3" />

**Don't narrate the feature.** A common LLM habit is a comment above every line, telling the story of how the feature gets from point A to point B:

```kotlin
// Here we get X from Y for my feat to work because A, B, C, D
val setSwitchForMyFeat = getSomethingFromSomewhere()

// We check if X is true because A, B, C, D
if (!setSwitchForMyFeat) {
    ...
}

// Only apply when we X because we have to A, B, C, D
getElementBecause()
```

It may seem harmless in one PR. After enough of them, the source looks like this, and you can't find the code under the comments.

<details>
<summary>Comment pollution</summary>

```java
public void executeFetchCommand() {
            // [PR #215: Bob says execution flag needs to toggle twice to wake up the thread pool binder]
            this.executionStatusProperty.set(true);
            
            // [PR #220: Temporary diagnostic flag to track command execution metrics in local storage]
            boolean metricFlagTriggered = false;

            DataEntity rawEntity = null;
            
            // [PR #301: Added retry loop because hardware team's firmware drops packets on odd seconds]
            for (int attempt = 0; attempt < 3; attempt++) {
                try {
                    // [PR #309: Wrapping repository call inside a try-catch because hardware team keeps changing pinouts]
                    rawEntity = this.repository.queryHardware();
                    if (rawEntity != null) {
                        break;
                    }
                } catch (Exception e) {
                    // [PR #312: Suppressing exception because telemetry service panics if unhandled runtime exception bubbles up]
                    System.err.println("WARN: Hardware attempt failed, retrying...");
                }
            }

            double processedValue = 0.0;

            // [PR #401: Fallback condition for null hardware response introduced during migration to cloud microservices]
            if (rawEntity == null) {
                // [PR #402: Using last valid cached reading so dashboard doesn't flatline during outages]
                processedValue = this.lastValidReading;
                metricFlagTriggered = true;
            } else {
                // [PR #411: Passing through pipeline aggregator because enterprise architecture mandated it in Sprint 4]
                double rawPayload = rawEntity.getPayload();

                // [PR #455: If packet is legacy format from old firmware, we must normalize the bit-shift scale]
                if (rawEntity.isLegacyPacket()) {
                    // [PR #456: Magic divider 10.0 derived from historical documentation found in Confluence]
                    processedValue = rawPayload / 10.0;
                    if (processedValue > 50.0) {
                        // [PR #457: Clamping value because sensor bug sends random spike arrays when battery is low]
                        processedValue = 49.99;
                    }
                } else {
                    // [PR #470: Standard smoothing filter loop requested by UX team to prevent UI number flickering]
                    double runningSum = 0.0;
                    for (int i = 0; i < 5; i++) {
                        runningSum += rawPayload;
                    }
                    processedValue = runningSum / 5.0;
                }
            }

            // [PR #499: Caching current state for the next intermittent connection failure]
            this.lastValidReading = processedValue;

            // [PR #512: Formatting string via ViewModel method instead of View because of strict separation rules]
            String finalString;
            if (metricFlagTriggered) {
                // [PR #515: Append warning tag if data is coming from cache fallback]
                double rounded = Math.round(processedValue * 100.0) / 100.0;
                finalString = "Current Monitored Temperature: " + rounded + " Celsius [CACHED BACKUP]";
            } else {
                double rounded = Math.round(processedValue * 100.0) / 100.0;
                finalString = "Current Monitored Temperature: " + rounded + " Celsius";
            }

            // [PR #618: Pushing data to observable property so UI binding threads catch the change event]
            this.formattedOutputProperty.set(finalString);

            // [PR #650: Extra safety notification broadcast for legacy mobile app sync adapter]
            if (this.executionStatusProperty.get()) {
                failureRetryCounter = 0;
            } else {
                failureRetryCounter++;
            }

            // [PR #724: Resetting execution flag down because modal dialog lifecycle hook expects a false state]
            this.executionStatusProperty.set(false);
        }
    }
```
</details>

<details>
<summary>The sum of all fears</summary>

```java
public void executeFetchCommand() {
    // toggling active flag twice per request lifecycle as mandated by the async
    // thread pool binder refactor (#912) because otherwise the consumer thread
    // blocks indefinitely waiting for an ACK that was deprecated in v1.4
    this.executionStatusProperty.set(true);
    
    // temp local metric tracking stub introduced during the Sprint 8 telemetry
    // audit (#1102), left here because QA dashboard still references it in
    // some legacy views even though nobody updates it
    boolean metricFlagTriggered = false;

    // initializing raw container to null to satisfy null-safety checks
    // introduced by the security compliance team in PR #1225 (overriding
    // standard builder pattern)
    DataEntity rawEntity = null;
    
    // retry loop added because of intermittent dropouts on the secondary bus
    // (#551); note: do not change attempt count to 5 or it hits the rate limit
    // imposed by the hardware team's patch (#778)
    for (int attempt = 0; attempt < 3; attempt++) {
        try {
            // wrapping repository fetch in try-catch because the pinout mapping
            // shifted during the cloud migration (#889) and throws random NPEs if the
            // handshake packet is malformed
            rawEntity = this.repository.queryHardware();
            
            // breaking out early if entity is valid, circumventing the old pipeline
            // validator bug discovered in #901
            if (rawEntity != null) {
                break;
            }
        } catch (Exception e) {
            // swallowing the exception here because the centralized telemetry service
            // panics and crashes the pod if unhandled runtime exceptions bubble up from
            // the hardware layer (patch for incident #INC-4402)
            System.err.println("WARN: Hardware attempt failed, retrying...");
        }
    }

    // initializing local accumulator variable; required by the decoupled
    // data-mapper pattern enforced by the architecture board back in Q2 (#334)
    double processedValue = 0.0;

    // checking for null entity resulting from the microservice timeout
    // threshold reduction (#1021)
    if (rawEntity == null) {
        // fallback to the cached register value so the front-end dashboard doesn't
        // flatline during network drops (temporary fix until #440 gets properly
        // resolved)
        processedValue = this.lastValidReading;
        
        // flipping metric flag so the UI renders the warning banner correctly
        // according to UX guidelines spec v3.2
        metricFlagTriggered = true;
    } else {
        // passing payload through the enterprise event aggregator pipeline
        // (mandated by the core framework upgrade in #505)
        double rawPayload = rawEntity.getPayload();

        // checking legacy packet flag to handle the firmware discrepancy
        // introduced when the manufacturer changed endianness without telling us
        // (#204)
        if (rawEntity.isLegacyPacket()) {
            // applying magic division factor of 10.0 found in the legacy Confluence docs;
            // removing this causes sensor values to display out of bounds because of
            // ticket #112
            processedValue = rawPayload / 10.0;
            
            // clamping the value because a firmware bug causes random spike arrays when
            // the battery is low (see Jira ticket HW-991)
            if (processedValue > 50.0) {
                processedValue = 49.99;
            }
        } else {
            // running smoothing filter requested by the UX team to prevent number
            // flickering on high-refresh monitors (#677)
            double runningSum = 0.0;
            
            // loop to average out jitter
            for (int i = 0; i < 5; i++) {
                runningSum += rawPayload;
            }
            processedValue = runningSum / 5.0;
        }
    }

    // caching current state into instance variable to prepare for the next
    // intermittent connection failure reported in #883
    this.lastValidReading = processedValue;

    // initializing format container; required because strict separation of
    // concerns rules forbid formatting inside the view layer (#210)
    String finalString;
    
    // conditional evaluation based on the backup metric flag toggled above
    // during the cloud migration fallback phase
    if (metricFlagTriggered) {
        // rounding decimal places and appending the backup warning tag for
        // compliance with data-integrity audit #771
        double rounded = Math.round(processedValue * 100.0) / 100.0;
        finalString = "Current Monitored Temperature: " + rounded + " Celsius [CACHED BACKUP]";
    } else {
        // standard rounding operation for live telemetry data streams
        // (standardized across all microservices in PR #512)
        double rounded = Math.round(processedValue * 100.0) / 100.0;
        finalString = "Current Monitored Temperature: " + rounded + " Celsius";
    }

    // pushing string payload into the observable property so UI binding
    // threads catch the change event without triggering a deadlock on the
    // JavaFX application thread (#412)
    this.formattedOutputProperty.set(finalString);

    // extra safety check for the mobile sync adapter heartbeat loop; resets
    // failure counter if property was active, otherwise increments it (patch
    // for bug #994)
    if (this.executionStatusProperty.get()) {
        failureRetryCounter = 0;
    } else {
        failureRetryCounter++;
    }

    // when doing a polling at the exact timing of the modal lifecycle it breaks
    // as a data race occurs (#1083) but it gets immediately patched by the
    // routing standard point (#445). We grab and snatch the call here (because
    // of #14 we cannot call directly the pointer) so setting it to false
    // prevents the cascading of the polling failure.
    this.executionStatusProperty.set(false);
}
```
</details>

**Explain a method in its signature.** A doc comment (KDoc or Javadoc) on the method is the standard way to say what it does. The IDE treats it as documentation and shows it wherever the method is used, so it helps other developers, and your future self.

```kotlin
/** Returns the cover art URL for [albumId], or null when the server has none. */
fun coverArtUrl(albumId: String): String?
```

**Don't restate the name.** A doc comment like "getServer: gets the server" tells the reader nothing.

**Any other comment has to be one of these:**

* **A hack.** An unknown reason forced a choice that doesn't look right.
* **A design choice that might change later.**
* **A section separator**, to make a long file easier to read, or a visual cue while you're still learning the architecture.

Adding a comment for the sake of the comment makes the PR a candidate for instant rejection. Java and Kotlin are verbose enough to explain how the code works, the IDE lets you follow the call chain, and the diff shows exactly where the changes are.

**Don't add long comments about unrelated topics to a file.** Features are code, not a manifest.

#### 2. Separation of concerns

**One function, one job.** A function that loads, checks, formats and saves is four functions.

**Helper methods go in a utility file** under `util`, not piled into the file of the feature that first needed them.

**No code nobody calls.** No getters or setters added in case they're useful later, and no second way to read the same preference.

**Use the words the codebase already uses.** A method name says what it does. Don't invent a term for your feature, nobody else will know to search for it.

**Don't create obscure helper methods.** No random helpers built from obscure regex and advanced Kotlin functions, named something like `ratatouille`, dropped into random files, with a 50 line comment explaining why they can't do better. If a human can't tell what's happening, it doesn't belong in the codebase.

This comes from unsupervised LLMs that were asked for a solution without a defined design. Start small, then expand into helper methods as you polish the feature. Each step you take with the LLM guides the design of the solution. This is called [Human in the Loop](https://hai.stanford.edu/ai-definitions/what-is-human-in-the-loop), and it's the best way to prevent this problem.

**Don't fix bugs on the fly.** You'll end up editing 50+ files and lose track of the problem you set out to solve.

This is a bad habit of LLMs. They announce a bug they found and fix it right there, which brings a long comment with it, adds files to the diff and pulls the PR away from its problem. A developer can judge whether a fix belongs in the PR. An LLM presents every one as a breakthrough, and repeats it each time it finds a bug that matches its training data.

---

If you write your own code, you're most likely doing all of this already. These rules are aimed at unsupervised LLM output.
