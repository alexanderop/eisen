package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.PaceTarget
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.feature.timer.DEFAULT_TIMERS
import io.github.alexanderop.eisen.feature.timer.MAX_OPEN_TIMER_SECONDS
import io.github.alexanderop.eisen.feature.timer.MAX_COUNTED_ROUNDS
import io.github.alexanderop.eisen.feature.timer.MINUTE_CALLS
import io.github.alexanderop.eisen.feature.timer.TIMER_LEAD_IN_SECONDS
import io.github.alexanderop.eisen.feature.timer.TimerCalls
import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.TimerPhase
import io.github.alexanderop.eisen.feature.timer.TimerPreset
import io.github.alexanderop.eisen.feature.timer.TimerRun
import io.github.alexanderop.eisen.feature.timer.TimerSession
import io.github.alexanderop.eisen.feature.timer.activeTime
import io.github.alexanderop.eisen.feature.timer.countsRoundsByTap
import io.github.alexanderop.eisen.feature.timer.isTimerOver
import io.github.alexanderop.eisen.feature.timer.timerConfig
import io.github.alexanderop.eisen.feature.timer.timerCues
import io.github.alexanderop.eisen.feature.timer.fourByFourGoal
import io.github.alexanderop.eisen.feature.timer.timerSeconds
import io.github.alexanderop.eisen.feature.timer.timerSpans
import io.github.alexanderop.eisen.feature.timer.timerSession
import io.github.alexanderop.eisen.feature.timer.timerSummary
import io.github.alexanderop.eisen.feature.timer.timerView
import io.github.alexanderop.eisen.feature.timer.TimerView
import io.github.alexanderop.eisen.feature.timer.wod.Wod
import io.github.alexanderop.eisen.feature.timer.wod.WodItem
import io.github.alexanderop.eisen.feature.timer.wod.WodUnit
import io.github.alexanderop.eisen.feature.timer.wod.FindExercise
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.timer.wod.itemAmount
import io.github.alexanderop.eisen.feature.timer.wod.itemText
import io.github.alexanderop.eisen.feature.timer.wod.wodDone
import io.github.alexanderop.eisen.feature.timer.wod.wodName
import io.github.alexanderop.eisen.feature.timer.wod.wodStep
import io.github.alexanderop.eisen.feature.timer.wod.findWod
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.feature.timer.wod.roundItems
import io.github.alexanderop.eisen.feature.timer.wod.roundLines
import io.github.alexanderop.eisen.feature.timer.wod.wodRound
import io.github.alexanderop.eisen.feature.timer.wod.wodRounds
import io.github.alexanderop.eisen.feature.timer.TimerOutcome
import io.github.alexanderop.eisen.feature.timer.wod.bestText
import io.github.alexanderop.eisen.feature.timer.wod.gapText
import io.github.alexanderop.eisen.feature.timer.wod.liveGap
import io.github.alexanderop.eisen.feature.timer.wod.roundsGap
import io.github.alexanderop.eisen.feature.timer.wod.roundsGapText
import io.github.alexanderop.eisen.feature.timer.splitTime
import io.github.alexanderop.eisen.feature.timer.timerOutcome
import io.github.alexanderop.eisen.feature.timer.presetActivity
import io.github.alexanderop.eisen.feature.timer.wodSteps
import io.github.alexanderop.eisen.feature.timer.wod.WodRest
import io.github.alexanderop.eisen.feature.timer.wod.isRest
import io.github.alexanderop.eisen.feature.timer.tapsPerRound
import io.github.alexanderop.eisen.feature.timer.wod.wodRest
import io.github.alexanderop.eisen.feature.timer.TimerCue
import io.github.alexanderop.eisen.feature.timer.VOICE_AFTER_BEEP
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_TEMPLATES
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingPlan
import io.github.alexanderop.eisen.feature.timer.boxing.boxingPlan
import io.github.alexanderop.eisen.feature.timer.boxing.boxingView
import io.github.alexanderop.eisen.feature.timer.boxing.comboCount
import io.github.alexanderop.eisen.feature.timer.boxing.comboSound
import io.github.alexanderop.eisen.feature.timer.boxing.soundCombo
import io.github.alexanderop.eisen.feature.timer.boxing.isAgain
import io.github.alexanderop.eisen.feature.timer.boxing.copiedToAll
import io.github.alexanderop.eisen.feature.timer.boxing.themeCombos
import io.github.alexanderop.eisen.feature.timer.boxing.toggledPick
import io.github.alexanderop.eisen.feature.timer.boxing.withRound
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_COMBOS
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingStyle
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingTheme
import io.github.alexanderop.eisen.feature.timer.boxing.duplicatedRound
import io.github.alexanderop.eisen.feature.timer.boxing.movedRound
import io.github.alexanderop.eisen.feature.timer.boxing.roundCombos
import io.github.alexanderop.eisen.feature.timer.boxing.templatePlan
import io.github.alexanderop.eisen.feature.timer.boxing.withoutRound
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_MOVES
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingCombo
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingFocus
import io.github.alexanderop.eisen.feature.timer.boxing.MAX_OWN_MOVES
import io.github.alexanderop.eisen.feature.timer.boxing.OwnCombo
import io.github.alexanderop.eisen.feature.timer.boxing.boxingTotals
import io.github.alexanderop.eisen.feature.timer.boxing.comboSounds
import io.github.alexanderop.eisen.feature.timer.boxing.ownCombo
import io.github.alexanderop.eisen.feature.timer.boxing.withOwn
import io.github.alexanderop.eisen.feature.timer.boxing.withOwnMoves
import io.github.alexanderop.eisen.feature.timer.boxing.withoutOwn

/*
 * The interval timers (Tabata, EMOM, AMRAP, For Time, Boxing). What a run sounds like is worked out once,
 * by `timerCues` in feature/timer/Timer.kt; here it becomes a schedule on the wall clock that the timer's
 * service plays, also with the screen off. Everything is derived from the run's timestamps and `now`.
 */

const val TIMER_SNACKBAR = "timer"
const val PRESET_NAME_LENGTH = 40

/** A second "+1 round" this soon after the last one is a bounce of the thumb, not a round. */
const val TAP_GUARD_MILLIS = 800L

/** The result ignores taps this long after it shows: the thumb that made the last tap may still be coming down. */
const val RESULT_GUARD_MILLIS = 1_000L

/** Long enough for "Workout complete" after the last beep before the service lets go. */
const val TIMER_TAIL_MILLIS = 3_000L

/** A short pulse when work starts, two when a rest starts, a long one at the end. */
val TIMER_WORK_VIBRATION: List<Long> = listOf(0, 200)
val TIMER_REST_VIBRATION: List<Long> = listOf(0, 150, 120, 150)
val TIMER_END_VIBRATION: List<Long> = listOf(0, 700)

/** A short tick with each combination the boxing coach calls. */
val TIMER_CALL_VIBRATION: List<Long> = listOf(0, 40)

private const val LEAD_IN_MILLIS = TIMER_LEAD_IN_SECONDS * 1000L

/** The config a mode opens with: the one it was last started with, or its default. */
fun lastTimerConfig(model: Model, mode: TimerMode): TimerConfig =
    timerConfig(model.state.timerConfigs[mode] ?: DEFAULT_TIMERS.getValue(mode))

/** The run that is going, paused or not. */
val Model.timerRun: TimerRun? get() = (timer as? TimerState.Running)?.run

/** When [run] runs out by itself on the wall clock, if it keeps going from now. An open For Time stops at its limit. */
fun timerEndsAt(run: TimerRun): Long =
    run.startedAt + run.paused + LEAD_IN_MILLIS + (timerSeconds(run.config) ?: MAX_OPEN_TIMER_SECONDS) * 1000L

internal fun timer(msg: Msg.Timer, model: Model, env: Env): Next {
    val running = model.timer as? TimerState.Running
    // A run that ran out before this Msg came ends first, whatever the Msg was.
    if (running != null && isTimerOver(running.run, env.now) && msg !is Msg.Timer.Release) {
        val (ended, cmds) = finishNaturally(model.copy(now = env.now), running.run, env)
        return ended and cmds
    }
    val result = model.timer as? TimerState.Finished
    // A chip of the result sits where the big button was: the thumb of the last tap does not choose one either.
    val chip = msg is Msg.Timer.SetActivity && msg.id == result?.session?.id
    val answer = msg is Msg.Timer.CorrectRounds || msg == Msg.Timer.Again || msg == Msg.Timer.UndoFinish || msg == Msg.Timer.Done || msg == Msg.Timer.DontCount || chip
    if (result != null && answer && env.now - result.at in 0 until RESULT_GUARD_MILLIS) return model.only()
    return when (msg) {
        is Msg.Timer.Open -> {
            // Boxing comes back with the rounds the lifter took off the end, while the process lives.
            val previous = msg.previousId?.let { id ->
                model.state.timerSessions.find { it.id == id && it.wodId == null && it.config.mode == msg.mode }
                    ?: return model.only()
            }
            val removed = if (msg.mode == TimerMode.BOXING && previous == null) model.boxingRemoved else emptyList()
            val config = previous?.let { timerConfig(it.config) } ?: lastTimerConfig(model, msg.mode)
            val setup = TimerSetup(config, removed = removed, fromTrain = msg.fromTrain, repeatName = previous?.name)
            model.nav { it.copy(tab = Tab.TIMER) }.copy(timerSetup = setup, now = env.now).only()
        }
        is Msg.Timer.OpenPreset -> {
            val preset = model.state.timerPresets.firstOrNull { it.id == msg.id } ?: return model.only()
            model.nav { it.copy(tab = Tab.TIMER) }.copy(timerSetup = TimerSetup(timerConfig(preset.config), preset.id, preset.name), now = env.now).only()
        }
        is Msg.Timer.StartPreset -> {
            if (model.timer is TimerState.Running) return model.only()
            val opened = timer(Msg.Timer.OpenPreset(msg.id), model, env).first
            if (opened.timerSetup?.presetId != msg.id) return model.only()
            timer(Msg.Timer.Start, opened, env)
        }
        is Msg.Timer.EditName -> {
            val setup = model.timerSetup
            if (setup?.presetId == null) return model.only()
            val name = msg.name.take(PRESET_NAME_LENGTH)
            if (name == setup.name) model.only() else model.timerSetup { it.copy(name = name) }.only()
        }
        is Msg.Timer.Edit -> {
            val setup = model.timerSetup
            if (setup == null || setup.config.mode != msg.config.mode) return model.only()
            if (setup.config.mode != TimerMode.BOXING) {
                val config = timerConfig(msg.config)
                if (config == setup.config) return model.only()
                val edited = model.timerSetup { it.copy(config = config) }
                if (setup.presetId != null || setup.repeatName != null) return edited.only()
                return edited.withState { it.copy(timerConfigs = it.timerConfigs + (config.mode to config)) }.only()
            }
            // Fewer rounds keep the ones that fell off the end, so raising the number brings them back.
            val plan = msg.config.boxing ?: setup.config.boxing ?: BoxingPlan(emptyList(), BoxingStyle.NAMES)
            val count = timerConfig(msg.config).rounds
            val all = plan.rounds + setup.removed
            val config = timerConfig(msg.config.copy(boxing = plan.copy(rounds = all.take(count))))
            // The sheet of a round that is gone closes, and a template can no longer be undone.
            val next = setup.copy(config = config, removed = all.drop(count), sheet = sheetAfter(setup.sheet, SheetEvent.Rounds(config.rounds)), template = null)
            if (next == setup) model.only() else boxingEdited(model, next).only()
        }
        is Msg.Timer.OpenRound -> {
            val setup = boxingSetup(model) ?: return model.only()
            if (msg.index !in 0 until setup.config.rounds || setup.sheet?.index == msg.index) return model.only()
            model.timerSetup { it.copy(sheet = sheetAfter(it.sheet, SheetEvent.Open(msg.index))) }.only()
        }
        Msg.Timer.CloseRound -> {
            val setup = model.timerSetup
            if (setup?.sheet == null) model.only() else model.timerSetup { it.copy(sheet = sheetAfter(it.sheet, SheetEvent.Close)) }.only()
        }
        is Msg.Timer.EditRound -> {
            val setup = boxingSetup(model) ?: return model.only()
            val plan = setup.config.boxing ?: return model.only()
            val old = plan.rounds.getOrNull(msg.index) ?: return model.only()
            // A new theme starts with all of its combinations; all of them picked is the same as none.
            val themed = if (msg.round.theme != old.theme) msg.round.copy(pick = emptyList()) else msg.round
            val all = themeCombos(themed.theme, plan.own).map { it.id }
            val round = if (all.isNotEmpty() && all.all { it in themed.pick }) themed.copy(pick = emptyList()) else themed
            replan(model, setup, withRound(plan, msg.index, round), SheetEvent.Edited(retheme = msg.index.takeIf { round.theme != old.theme }))
        }
        is Msg.Timer.CopyToAll -> {
            val setup = boxingSetup(model) ?: return model.only()
            val plan = setup.config.boxing ?: return model.only()
            if (msg.index !in plan.rounds.indices) return model.only()
            replan(model, setup, copiedToAll(plan, msg.index), SheetEvent.CopiedToAll)
        }
        is Msg.Timer.MoveRound -> {
            val setup = boxingSetup(model) ?: return model.only()
            val plan = setup.config.boxing ?: return model.only()
            if (msg.from !in plan.rounds.indices || msg.to !in plan.rounds.indices || msg.from == msg.to) return model.only()
            // One place at a time, so a drag over several places is the same as the arrows tapped as often.
            val step = if (msg.to > msg.from) 1 else -1
            var moved = plan
            if (step > 0) for (at in msg.from until msg.to) moved = movedRound(moved, at, 1)
            else for (at in msg.from downTo msg.to + 1) moved = movedRound(moved, at, -1)
            replan(model, setup, moved, SheetEvent.Moved(msg.from, msg.to))
        }
        is Msg.Timer.DuplicateRound -> {
            val setup = boxingSetup(model) ?: return model.only()
            val plan = setup.config.boxing ?: return model.only()
            val copied = duplicatedRound(plan, msg.index)
            if (copied === plan) return model.only()
            replan(model, setup, copied, SheetEvent.Duplicated(msg.index))
        }
        is Msg.Timer.RemoveRound -> {
            val setup = boxingSetup(model) ?: return model.only()
            val plan = setup.config.boxing ?: return model.only()
            val left = withoutRound(plan, msg.index)
            if (left === plan) return model.only()
            replan(model, setup, left, SheetEvent.Removed(msg.index, left.rounds.size))
        }
        is Msg.Timer.ApplyTemplate -> {
            val template = BOXING_TEMPLATES.getOrNull(msg.index) ?: return model.only()
            val setup = boxingSetup(model) ?: return model.only()
            val plan = setup.config.boxing ?: return model.only()
            // The lifter's choice of names or numbers stays: a template is about the rounds.
            val applied = templatePlan(template.rounds, setup.config.rounds, plan)
            if (applied == plan) return model.only()
            // Its Undo stands next to the chips until the next edit, or for a few seconds.
            val sheet = sheetAfter(setup.sheet, SheetEvent.Edited())
            boxingEdited(model, setup.copy(config = setup.config.copy(boxing = applied), template = TemplateUndo(plan, env.now), removed = emptyList(), sheet = sheet)) and
                Cmd.After(TEMPLATE_UNDO_MILLIS, Msg.Timer.ForgetTemplate(env.now))
        }
        Msg.Timer.UndoTemplate -> {
            val setup = boxingSetup(model) ?: return model.only()
            val template = setup.template ?: return model.only()
            boxingEdited(model, setup.copy(config = timerConfig(setup.config.copy(boxing = template.before)), template = null)).only()
        }
        is Msg.Timer.ForgetTemplate -> {
            val setup = model.timerSetup
            if (setup?.template?.at != msg.at) model.only() else model.timerSetup { it.copy(template = null) }.only()
        }
        is Msg.Timer.SetStyle -> {
            val setup = boxingSetup(model) ?: return model.only()
            val plan = setup.config.boxing ?: return model.only()
            if (plan.style == msg.style) model.only() else boxingEdited(model, setup.copy(config = setup.config.copy(boxing = plan.copy(style = msg.style)), template = null)).only()
        }
        is Msg.Timer.SetKnownCombos -> {
            if (boxingSetup(model) == null || running != null) return model.only()
            val selection = msg.selection.validated()
            if (selection == model.state.knownCombos) return model.only()
            model.withState { it.copy(knownCombos = selection) }.only()
        }
        is Msg.Timer.Listen -> {
            // Each tap the next combination of the round, in order, and the sheet names it.
            val setup = boxingSetup(model) ?: return model.only()
            val plan = model.state.knownCombos.forSession(setup.config).boxing ?: return model.only()
            val round = plan.rounds.getOrNull(msg.index) ?: return model.only()
            val combos = if (round.theme == BoxingTheme.FREESTYLE) emptyList() else roundCombos(round, plan.own)
            if (combos.isEmpty()) return model.only()
            val heard = setup.sheet?.heard
            val combo = combos[(combos.indexOfFirst { it.id == heard } + 1) % combos.size]
            model.timerSetup { it.copy(sheet = sheetAfter(it.sheet, SheetEvent.Heard(combo.id))) } and playCombo(combo, plan.style)
        }
        is Msg.Timer.PlayCombo -> {
            val plan = boxingSetup(model)?.config?.boxing ?: return model.only()
            val combo = themeCombos(BoxingTheme.MIX, plan.own).firstOrNull { it.id == msg.id } ?: return model.only()
            model and playCombo(combo, plan.style)
        }
        is Msg.Timer.ListenMoves -> {
            val plan = boxingSetup(model)?.config?.boxing ?: return model.only()
            if (msg.moves.isEmpty() || msg.moves.size > MAX_OWN_MOVES || msg.moves.any { id -> BOXING_MOVES.none { it.id == id } }) return model.only()
            model and playCombo(ownCombo(OwnCombo("own-0", msg.moves)), plan.style)
        }
        is Msg.Timer.SetStance -> {
            val setup = boxingSetup(model) ?: return model.only()
            val plan = setup.config.boxing ?: return model.only()
            if (plan.stance == msg.stance) model.only() else replan(model, setup, plan.copy(stance = msg.stance))
        }
        is Msg.Timer.SetRoom -> {
            val setup = boxingSetup(model) ?: return model.only()
            val plan = setup.config.boxing ?: return model.only()
            if (plan.room == msg.room) model.only() else replan(model, setup, plan.copy(room = msg.room))
        }
        is Msg.Timer.SaveOwn -> {
            val setup = boxingSetup(model) ?: return model.only()
            val plan = setup.config.boxing ?: return model.only()
            val saved = if (msg.id == null) withOwn(plan, msg.moves) else withOwnMoves(plan, msg.id, msg.moves)
            if (saved === plan) return model.only()
            // Made from the "My combos" tile of a round: that round calls it from now on.
            val at = msg.round?.takeIf { msg.id == null }
            val round = at?.let { saved.rounds.getOrNull(it) }
            val next = if (at == null || round == null) saved else withRound(saved, at, round.copy(theme = BoxingTheme.OWN, pick = emptyList()))
            replan(model, setup.copy(combo = null), next, SheetEvent.Edited(retheme = at.takeIf { round != null && round.theme != BoxingTheme.OWN }))
        }
        is Msg.Timer.NewCombo -> {
            val setup = boxingSetup(model) ?: return model.only()
            if (setup.combo != null || (msg.round != null && msg.round !in 0 until setup.config.rounds)) return model.only()
            model.timerSetup { it.copy(combo = ComboBuild.New(msg.round)) }.only()
        }
        is Msg.Timer.EditOwn -> {
            val setup = boxingSetup(model) ?: return model.only()
            if (setup.combo != null || setup.config.boxing?.own?.none { it.id == msg.id } != false) return model.only()
            model.timerSetup { it.copy(combo = ComboBuild.Edit(msg.id)) }.only()
        }
        Msg.Timer.CloseCombo -> if (model.timerSetup?.combo == null) model.only() else model.timerSetup { it.copy(combo = null) }.only()
        Msg.Timer.OpenPicks, Msg.Timer.ClosePicks, Msg.Timer.PickAll, Msg.Timer.PickNone, is Msg.Timer.TogglePick -> picks(msg, model)
        is Msg.Timer.DeleteOwn -> {
            val setup = boxingSetup(model) ?: return model.only()
            val plan = setup.config.boxing ?: return model.only()
            val left = withoutOwn(plan, msg.id)
            if (left === plan) return model.only()
            // The builder that edited it closes with it.
            val (edited, cmds) = replan(model, setup.copy(combo = setup.combo.takeIf { it != ComboBuild.Edit(msg.id) }), left)
            val after = edited.timerSetup?.config?.boxing ?: left
            edited.undo { it.copy(deletedOwn = DeletedOwn(plan, after)) } and cmds +
                Cmd.Ui(UiEvent.Snackbar("Combination deleted", actionLabel = "Undo", onAction = Msg.Timer.UndoDeleteOwn, tag = TIMER_SNACKBAR))
        }
        Msg.Timer.UndoDeleteOwn -> {
            val deleted = model.undo.deletedOwn ?: return model.only()
            val cleared = model.undo { it.copy(deletedOwn = null) }
            val setup = boxingSetup(cleared)
            // Only while nothing else changed the plan since: an Undo never takes a later edit back.
            if (setup?.config?.boxing != deleted.after) return cleared.only()
            replan(cleared, setup, deleted.before)
        }
        Msg.Timer.CloseSetup -> {
            val setup = model.timerSetup ?: return model.only()
            val closed = model.copy(timerSetup = null, now = env.now)
            if (setup.fromTrain) nav(Msg.Nav.ShowTrain(), closed, env) else closed.only()
        }
        is Msg.Timer.SetHeartGoal -> {
            val run = running?.run ?: return model.only()
            if (run.wod != null) return model.only()
            val config = timerConfig(run.config.copy(heart = msg.goal))
            if (config == run.config) return model.only()
            val changed = run.copy(config = config)
            // The mode opens with the new goal too, when this run is what it was last set to.
            val kept = if (model.state.timerConfigs[config.mode] != run.config) model
            else model.withState { it.copy(timerConfigs = it.timerConfigs + (config.mode to config)) }
            kept.copy(timer = running.copy(run = changed, heartCalls = emptySet())) and Cmd.SaveTimer(changed)
        }
        is Msg.Timer.SetCalls -> {
            // The segmented choice only offers these; anything else from a backup becomes the nearest one below.
            val minutes = MINUTE_CALLS.last { it <= maxOf(0, msg.calls.minutes) }
            model.withState { state -> state.settings { it.copy(timerCalls = msg.calls.copy(minutes = minutes)) } }.only()
        }
        Msg.Timer.PlaySample -> model and Cmd.PlayTimerSound("halfway")
        is Msg.Timer.SavePreset -> savePreset(model, msg.name, env)
        Msg.Timer.UpdatePreset -> {
            val setup = model.timerSetup ?: return model.only()
            val preset = presetOf(model, setup) ?: return model.only()
            // A name cleared to nothing keeps the one it had.
            val name = setup.name.trim().ifEmpty { preset.name }
            val updated = preset.copy(name = name, config = setup.config)
            if (updated == preset) return (if (name == setup.name) model else model.timerSetup { it.copy(name = name) }).only()
            // Confirmed where it was tapped ("Saved"), not by a snackbar over the Start button.
            model.withState { state -> state.copy(timerPresets = state.timerPresets.map { if (it.id == preset.id) updated else it }) }
                .timerSetup { it.copy(name = name) }.only()
        }
        is Msg.Timer.DeletePreset -> {
            val index = model.state.timerPresets.indexOfFirst { it.id == msg.id }
            if (index == -1) return model.only()
            val preset = model.state.timerPresets[index]
            val setup = model.timerSetup?.let { if (it.presetId == msg.id) it.copy(presetId = null) else it }
            model.withState { it.copy(timerPresets = it.timerPresets.filter { saved -> saved.id != msg.id }) }
                .undo { it.copy(deletedPreset = DeletedPreset(preset, index)) }.copy(timerSetup = setup) and
                Cmd.Ui(UiEvent.Snackbar("Deleted ${preset.name}", actionLabel = "Undo", onAction = Msg.Timer.UndoDeletePreset, tag = TIMER_SNACKBAR))
        }
        Msg.Timer.UndoDeletePreset -> {
            val deleted = model.undo.deletedPreset ?: return model.only()
            val cleared = model.undo { it.copy(deletedPreset = null) }
            if (model.state.timerPresets.any { it.id == deleted.preset.id }) return cleared.only()
            cleared.withState { state ->
                state.copy(timerPresets = state.timerPresets.toMutableList().apply { add(deleted.index.coerceIn(0, size), deleted.preset) })
            }.only()
        }
        Msg.Timer.Start -> {
            val setup = model.timerSetup ?: return model.only()
            if (model.timer is TimerState.Running) return model.only()
            val name = setup.presetId?.let { id -> model.state.timerPresets.firstOrNull { it.id == id }?.name } ?: setup.repeatName ?: setup.config.mode.title
            // A saved boxing timer has combinations of its own. The mode's plan keeps the lifter's others.
            startTimer(model, setup.config, name, env, remember = setup.repeatName == null && (setup.presetId == null || setup.config.mode != TimerMode.BOXING))
        }
        Msg.Timer.Again -> {
            val finished = model.timer as? TimerState.Finished ?: return model.only()
            // A WOD starts again as it is now, or as it ran when it was deleted meanwhile.
            val wod = finished.wod?.let { findWod(model.state.wods, it.id) ?: it }
            if (wod != null) startWod(model, wod, env)
            else startTimer(model, timerConfig(finished.session.config), finished.session.name, env, remember = false)
        }
        Msg.Timer.Pause -> {
            val run = running?.run ?: return model.only()
            if (run.pausedAt != null) return model.only()
            val paused = run.copy(pausedAt = env.now)
            model.copy(timer = running.copy(run = paused), now = env.now) and
                listOf(Cmd.SaveTimer(paused), Cmd.ScheduleTimer(emptyList(), emptyList(), awakeUntil = null), Cmd.ShowTimer(timerNotice(paused, env.now, model.state)))
        }
        Msg.Timer.Resume -> {
            val run = running?.run ?: return model.only()
            val pausedAt = run.pausedAt ?: return model.only()
            val gap = env.now - pausedAt
            val resumed = run.copy(
                startedAt = run.startedAt + minOf(0L, gap),
                pausedAt = null, paused = run.paused + maxOf(0L, gap),
            )
            model.copy(timer = running.copy(run = resumed), now = env.now) and
                listOf(Cmd.SaveTimer(resumed), schedule(model, resumed, env.now), Cmd.ShowTimer(timerNotice(resumed, env.now, model.state)))
        }
        Msg.Timer.End -> {
            if (running == null || running.ending) return model.only()
            // Nothing was done yet: it closes without a question and without a history entry.
            if (timerView(running.run.config, activeTime(running.run, env.now)).phase == TimerPhase.READY) closeRun(model, env)
            else model.copy(timer = running.copy(ending = true), now = env.now).only()
        }
        Msg.Timer.SkipPhase -> {
            val run = running?.run ?: return model.only()
            skipPhase(model, running, run, env)
        }
        Msg.Timer.KeepGoing -> if (running?.ending == true) model.copy(timer = running.copy(ending = false), now = env.now).only() else model.only()
        Msg.Timer.SaveAndEnd -> {
            val run = running?.run ?: return model.only()
            val session = timerSession(run, env.now, finished = false) ?: return closeRun(model, env)
            fileRun(model, session, run, env.now, env.now) and listOf(Cmd.SaveTimer(null), Cmd.HideTimer)
        }
        Msg.Timer.Discard -> if (running == null) model.only() else closeRun(model, env)
        Msg.Timer.Finish -> {
            val run = running?.run ?: return model.only()
            // A WOD finishes with the tap of its last step, or ends early through "End".
            if (run.config.mode != TimerMode.FOR_TIME || run.wod != null) return model.only()
            val session = timerSession(run, env.now, finished = true) ?: return model.only()
            fileRun(model, session, run, env.now, env.now) and listOf(Cmd.SaveTimer(null), Cmd.HideTimer)
        }
        Msg.Timer.Tap -> {
            val run = running?.run ?: return model.only()
            val phase = timerView(run.config, activeTime(run, env.now)).phase
            if (!countsRoundsByTap(run.config.mode) || run.pausedAt != null || phase == TimerPhase.READY) return model.only()
            val wod = run.wod
            if (wod != null && wodDone(wod, run.taps)) return model.only()
            // A rest is counted by the clock: its button is "Skip rest".
            if (runRest(run, env.now) != null) return model.only()
            val last = running.tappedAt
            if (last != null && env.now - last in 0 until TAP_GUARD_MILLIS) return model.only()
            // A WOD keeps the time of every tap, so a later run can be measured against this one.
            val tapped = run.copy(taps = run.taps + 1, splits = if (wod != null) run.splits + splitTime(run, env.now) else run.splits)
            // The tap that ends a round of a For Time is felt more.
            val roundDone = wod != null && wod.timer.mode == TimerMode.FOR_TIME && tapped.taps % tapsPerRound(wod) == 0
            val felt = if (model.state.settings.haptics) listOf(Cmd.Ui(UiEvent.Haptic(if (roundDone) Feel.SUCCESS else Feel.TAP))) else emptyList()
            // The tap of the last step stops the clock: the run is complete now, and its result can take that tap back.
            if (wod != null && wodDone(wod, tapped.taps)) {
                val session = timerSession(tapped, env.now, finished = true) ?: return model.only()
                return fileRun(model, session, tapped, env.now, env.now, undo = tapped) and listOf<Cmd>(Cmd.SaveTimer(null), Cmd.HideTimer) + felt
            }
            model.copy(timer = running.copy(run = tapped, tappedAt = env.now), now = env.now) and
                listOf<Cmd>(Cmd.SaveTimer(tapped)) + restCuesAfter(model, run, tapped, env.now) + noticeAfterTap(model, run, tapped, env.now) + felt
        }
        Msg.Timer.SkipRest -> {
            val run = running?.run ?: return model.only()
            if (runRest(run, env.now) == null) return model.only()
            val skipped = run.copy(restSkipped = run.taps)
            model.copy(timer = running.copy(run = skipped), now = env.now) and
                listOf<Cmd>(Cmd.SaveTimer(skipped)) + restCuesAfter(model, run, skipped, env.now) + noticeAfterTap(model, run, skipped, env.now)
        }
        Msg.Timer.UndoFinish -> {
            val finished = model.timer as? TimerState.Finished ?: return model.only()
            val ended = finished.undo ?: return model.only()
            // The run carries on from its timestamps, so the clock shows the time that really passed.
            val back = undoneRun(ended)
            // Like a start: the run covers a rest begun meanwhile and a hold timer.
            val (stopped, stopCmds) = stopRest(model)
            stopped.withState { state -> state.copy(timerSessions = state.timerSessions.filter { it.id != finished.session.id }) }
                .copy(timer = TimerState.Running(back), pendingStart = null, now = env.now) and
                stopCmds + listOf(Cmd.SaveTimer(back), schedule(model, back, env.now), Cmd.ShowTimer(timerNotice(back, env.now, model.state)))
        }
        Msg.Timer.Untap -> {
            val run = running?.run ?: return model.only()
            if (!countsRoundsByTap(run.config.mode) || run.taps == 0) return model.only()
            val untapped = undoneRun(run)
            model.copy(timer = running.copy(run = untapped), now = env.now) and
                listOf<Cmd>(Cmd.SaveTimer(untapped)) + restCuesAfter(model, run, untapped, env.now) + noticeAfterTap(model, run, untapped, env.now)
        }
        is Msg.Timer.CorrectRounds -> {
            val finished = model.timer as? TimerState.Finished ?: return model.only()
            val session = finished.session
            // Erased or replaced by a backup meanwhile: there is no history entry left to correct.
            if (!countsRoundsByTap(session.config.mode) || model.state.timerSessions.none { it.id == session.id }) return model.only()
            val corrected = session.copy(rounds = (session.rounds.toLong() + msg.by).coerceIn(0, MAX_COUNTED_ROUNDS.toLong()).toInt())
            if (corrected == session) return model.only()
            // The result and the history entry are the same session.
            model.withState { state -> state.copy(timerSessions = state.timerSessions.map { if (it.id == session.id) corrected else it }) }
                .copy(timer = finished.copy(session = corrected)).only()
        }
        is Msg.Timer.SetActivity -> {
            val saved = model.state.timerSessions.firstOrNull { it.id == msg.id } ?: return model.only()
            // A WOD is what it was: it takes no activity.
            if (saved.wodId != null || saved.activity == msg.activity) return model.only()
            val changed = saved.copy(activity = msg.activity)
            // The result that shows it and the history entry are the same session.
            val shown = result?.takeIf { it.session.id == msg.id }
            model.withState { state -> state.copy(timerSessions = state.timerSessions.map { if (it.id == msg.id) changed else it }) }
                .let { if (shown == null) it else it.copy(timer = shown.copy(session = changed)) }.only()
        }
        is Msg.Timer.SetSpare -> {
            val saved = model.state.timerSessions.firstOrNull { it.id == msg.id } ?: return model.only()
            if (saved.config.mode != TimerMode.NORWEGIAN || saved.spare == msg.spare) return model.only()
            val changed = saved.copy(spare = msg.spare)
            val shown = result?.takeIf { it.session.id == msg.id }
            model.withState { state -> state.copy(timerSessions = state.timerSessions.map { if (it.id == msg.id) changed else it }) }
                .let { if (shown == null) it else it.copy(timer = shown.copy(session = changed)) }.only()
        }
        Msg.Timer.Tick -> {
            val run = running?.run ?: return model.only()
            val ticked = model.copy(now = env.now)
            // The phase or the round changed: the notification says so.
            val notice = timerNotice(run, env.now, model.state)
            if (notice == timerNotice(run, model.now, model.state)) ticked.only() else ticked and Cmd.ShowTimer(notice)
        }
        Msg.Timer.Done -> if (model.timer !is TimerState.Finished) model.only()
        else model.nav { it.copy(tab = Tab.TIMER) }.copy(timer = null, timerSetup = null, now = env.now).only()
        Msg.Timer.DontCount -> {
            val finished = result ?: return model.only()
            val closed = timer(Msg.Timer.Done, model, env).first
            // Back to the WOD it was a run of, while it still exists.
            val back = finished.wod?.let { findWod(model.state.wods, it.id) }
                ?.let { wod -> closed.wods { it.copy(detail = wod.id) } } ?: closed
            val index = model.state.timerSessions.indexOfFirst { it.id == finished.session.id }
            if (index == -1) return back.only()
            back.withState { it.copy(timerSessions = it.timerSessions.filter { saved -> saved.id != finished.session.id }) }
                .undo { it.copy(deletedTimer = DeletedTimerSession(finished.session, index)) } and
                Cmd.Ui(UiEvent.Snackbar("Run not counted", actionLabel = "Undo", onAction = Msg.Timer.UndoDeleteSession, tag = TIMER_SNACKBAR))
        }
        // Another run started meanwhile and owns the service now.
        is Msg.Timer.Release -> {
            // Live training uses the same service and may have started during the final call.
            if (model.timerRun != null || model.state.liveTraining?.reviewing == false) model.only()
            else model and Cmd.HideTimer
        }
        is Msg.Timer.DeleteSession -> {
            val index = model.state.timerSessions.indexOfFirst { it.id == msg.id }
            if (index == -1) return model.only()
            val session = model.state.timerSessions[index]
            model.withState { it.copy(timerSessions = it.timerSessions.filter { saved -> saved.id != msg.id }) }
                .undo { it.copy(deletedTimer = DeletedTimerSession(session, index)) } and
                recordDeleted("Timer deleted", Msg.Timer.UndoDeleteSession, HISTORY_SNACKBAR)
        }
        Msg.Timer.UndoDeleteSession -> {
            val deleted = model.undo.deletedTimer ?: return model.only()
            val cleared = model.undo { it.copy(deletedTimer = null) }
            if (model.state.timerSessions.any { it.id == deleted.session.id }) return cleared.only()
            cleared.withState { state ->
                state.copy(timerSessions = state.timerSessions.toMutableList().apply { add(deleted.index.coerceIn(0, size), deleted.session) })
            }.only()
        }
    }
}

/** Says [combo] the way a run calls it: its recording, or one of the lifter's own move by move. It beeps where a recording is missing. */
private fun playCombo(combo: BoxingCombo, style: BoxingStyle): Cmd {
    val sounds = comboSounds(combo, style)
    return if (sounds.size == 1) Cmd.PlayTimerSound(sounds.single().second, fallback = "beep")
    else Cmd.PlayTimerSounds(sounds.map { (at, sound) -> TimerSound(at, sound) }, fallback = "beep")
}

/** The setup open in the Timer tab when it is a boxing one. */
fun boxingSetup(model: Model): TimerSetup? = model.timerSetup?.takeIf { it.config.mode == TimerMode.BOXING }

/** A template's Undo stands next to the chips this long. */
const val TEMPLATE_UNDO_MILLIS = 6_000L

/** The boxing setup with [plan]: an edit, so a template can no longer be undone. [sheet] says what it did to the open round sheet. */
private fun replan(model: Model, setup: TimerSetup, plan: BoxingPlan, sheet: SheetEvent = SheetEvent.Edited()): Next {
    val config = timerConfig(setup.config.copy(rounds = plan.rounds.size, boxing = plan))
    val next = setup.copy(config = config, template = null, sheet = sheetAfter(setup.sheet, sheet))
    return if (next == setup) model.only() else boxingEdited(model, next).only()
}

/**
 * The list of the open round sheet's combinations, see [Picks]: open and close it, and check what the
 * round calls. All of them checked is the same as none picked: the round calls all.
 */
private fun picks(msg: Msg.Timer, model: Model): Next {
    val setup = boxingSetup(model) ?: return model.only()
    val sheet = setup.sheet ?: return model.only()
    val plan = setup.config.boxing ?: return model.only()
    val round = plan.rounds.getOrNull(sheet.index) ?: return model.only()
    // A freestyle round has nothing to pick, and a "build" round adds up its own.
    if (round.theme == BoxingTheme.FREESTYLE || round.theme == BoxingTheme.BUILD) return model.only()
    val open = sheet.picks
    val (pick, picks) = when (msg) {
        Msg.Timer.OpenPicks -> return if (open != null) model.only() else model.timerSetup { it.copy(sheet = sheetAfter(sheet, SheetEvent.PickList(Picks.SHOWN))) }.only()
        Msg.Timer.ClosePicks -> return if (open == null) model.only() else model.timerSetup { it.copy(sheet = sheetAfter(sheet, SheetEvent.PickList(null))) }.only()
        Msg.Timer.PickAll -> emptyList<String>() to Picks.SHOWN
        Msg.Timer.PickNone -> emptyList<String>() to Picks.NONE_YET
        is Msg.Timer.TogglePick -> {
            val all = themeCombos(round.theme, plan.own).map { it.id }
            if (msg.id !in all) return model.only()
            val next = if (pickChoice(round, open) == PickChoice.NoneYet) listOf(msg.id) else toggledPick(round, msg.id, plan.own)
            (if (next.size == all.size) emptyList() else next) to Picks.SHOWN
        }
        else -> return model.only()
    }
    if (open == null) return model.only()
    if (pick == round.pick) return if (picks == open) model.only() else model.timerSetup { it.copy(sheet = sheetAfter(sheet, SheetEvent.PickList(picks))) }.only()
    return replan(model, setup, withRound(plan, sheet.index, round.copy(pick = pick)), SheetEvent.Picked(picks))
}

/** What changed for the open round sheet of a boxing setup, see [sheetAfter]. */
sealed interface SheetEvent {
    /** The sheet of round [index] opens. Another round's sheet gives way to it. */
    data class Open(val index: Int) : SheetEvent

    data object Close : SheetEvent

    /** The number of rounds is now [count]: the sheet of a round past it closes. */
    data class Rounds(val count: Int) : SheetEvent

    /** "Listen" played [combo] of the sheet's round. */
    data class Heard(val combo: String) : SheetEvent

    /** The plan was edited where it is: nothing is "copied" any more. Round [retheme] got another theme: its sheet forgets what it played. */
    data class Edited(val retheme: Int? = null) : SheetEvent

    /** The sheet's round was copied to all rounds. */
    data object CopiedToAll : SheetEvent

    /** Round [from] was moved to place [to], one place at a time. */
    data class Moved(val from: Int, val to: Int) : SheetEvent

    /** Round [index] was copied into the place after it. */
    data class Duplicated(val index: Int) : SheetEvent

    /** Round [index] was removed, [left] rounds are left. */
    data class Removed(val index: Int, val left: Int) : SheetEvent

    /** The list of the round's combinations opened, closed ([picks] null) or showed none checked, without a change of the plan. */
    data class PickList(val picks: Picks?) : SheetEvent

    /** What the round calls was checked in its list, which is in state [picks] now. */
    data class Picked(val picks: Picks) : SheetEvent
}

/**
 * The open round sheet after [event], the one place it changes (see [RoundSheet]). A sheet stays with
 * its round when the rounds move; one whose round is gone shows the round in its place, as a fresh sheet,
 * so what it said and played about the old round goes with it.
 */
internal fun sheetAfter(sheet: RoundSheet?, event: SheetEvent): RoundSheet? = when (event) {
    is SheetEvent.Open -> if (sheet?.index == event.index) sheet else RoundSheet(event.index)
    SheetEvent.Close -> null
    is SheetEvent.Rounds -> sheet?.takeIf { it.index < event.count }
    is SheetEvent.Heard -> sheet?.copy(heard = event.combo)
    is SheetEvent.Edited -> sheet?.copy(copied = false, heard = sheet.heard.takeIf { event.retheme != sheet.index })
    SheetEvent.CopiedToAll -> sheet?.copy(copied = true)
    is SheetEvent.PickList -> sheet?.copy(picks = event.picks)
    is SheetEvent.Picked -> sheet?.copy(copied = false, picks = event.picks)
    is SheetEvent.Moved -> sheet?.let {
        val index = when {
            it.index == event.from -> event.to
            event.to > event.from && it.index in event.from + 1..event.to -> it.index - 1
            event.to < event.from && it.index in event.to until event.from -> it.index + 1
            else -> it.index
        }
        it.copy(index = index, copied = false)
    }
    // The sheet goes on with the copy, which is the same round.
    is SheetEvent.Duplicated -> sheet?.let { it.copy(index = if (it.index >= event.index) it.index + 1 else it.index, copied = false) }
    is SheetEvent.Removed -> sheet?.let {
        when {
            // The round that took the removed one's place: another round, a fresh sheet.
            it.index == event.index -> RoundSheet(minOf(it.index, event.left - 1))
            it.index > event.index -> it.copy(index = it.index - 1, copied = false)
            else -> it.copy(copied = false)
        }
    }
}

/**
 * [setup] after an edit of the boxing setup. Every edit is kept at once as the mode's last config, so
 * leaving and coming back shows the same plan; the rounds taken off the end are kept while the process lives.
 * One of a saved timer stays with it until "Update preset": the mode's own plan has combinations of its own to lose.
 */
private fun boxingEdited(model: Model, setup: TimerSetup): Model {
    if (setup.presetId != null || setup.repeatName != null) return model.copy(timerSetup = setup)
    return model.copy(timerSetup = setup, boxingRemoved = setup.removed)
        .withState { it.copy(timerConfigs = it.timerConfigs + (TimerMode.BOXING to setup.config)) }
}

/** The saved timer [setup] belongs to, if it still exists. */
fun presetOf(model: Model, setup: TimerSetup): TimerPreset? = setup.presetId?.let { id -> model.state.timerPresets.firstOrNull { it.id == id } }

/**
 * The setup is saved as it is: "Save as preset" reads "Saved" until the numbers change, and
 * "Update preset" only shows once the numbers or the name differ from the saved timer.
 */
fun setupSaved(model: Model, setup: TimerSetup): Boolean = presetOf(model, setup)?.config == setup.config
fun setupChanged(model: Model, setup: TimerSetup): Boolean =
    presetOf(model, setup)?.let { it.config != setup.config || (setup.name.trim().isNotEmpty() && setup.name.trim() != it.name) } == true

private fun savePreset(model: Model, name: String, env: Env): Next {
    val setup = model.timerSetup ?: return model.only()
    val typed = name.trim().take(PRESET_NAME_LENGTH)
    val preset = TimerPreset(env.newId(), typed.ifEmpty { defaultPresetName(setup.config.mode, model.state.timerPresets) }, setup.config)
    // Confirmed where it was tapped ("Saved"), not by a snackbar over the Start button.
    return model.withState { it.copy(timerPresets = it.timerPresets + preset) }.timerSetup { it.copy(presetId = preset.id, name = preset.name) }.only()
}

/** What "Save as preset" offers as the name: "Tabata", or "Tabata 2", "Tabata 3"... when taken. The numbers are in its second line. */
fun defaultPresetName(mode: TimerMode, presets: List<TimerPreset>): String {
    val taken = presets.map { it.name }.toSet()
    if (mode.title !in taken) return mode.title
    return generateSequence(2) { it + 1 }.map { "${mode.title} $it" }.first { it !in taken }
}

/**
 * A new run of [config] from now: a rest that runs ends and whatever lay over the workout goes (the run
 * covers the workout, which stays as it is underneath), and the config becomes the one its mode opens with.
 * A run of a [wod] carries it and leaves that config alone: a WOD is not how the lifter set the mode. Neither is one
 * without [remember]: "Again" runs what already ran, with the combinations of that session only.
 */
private fun startTimer(model: Model, config: TimerConfig, name: String, env: Env, wod: Wod? = null, remember: Boolean = true, target: PaceTarget = PaceTarget.LAST): Next {
    if (model.state.liveTraining != null) return model.copy(pendingStart = null, liveMinimised = false).only()
    val kept = if (wod != null || !remember) model else model.withState { it.copy(timerConfigs = it.timerConfigs + (config.mode to config)) }
    // Asked before the run, not over its lead-in: the run starts with the answer, whatever it is.
    if (!model.notifications.granted && !model.notifications.asked) {
        return kept.notifications { it.copy(asked = true) }.copy(pendingStart = PendingStart(config, name, wod, target), now = env.now) and
            listOf(Cmd.MarkNotificationsAsked, Cmd.Ui(UiEvent.RequestNotificationPermission))
    }
    // A boxing run picks its combinations with a seed of its own, so a reload calls the same ones and "Again" others.
    val seed = if (config.mode == TimerMode.BOXING) env.newSeed() else null
    // The ranges of a 4×4 follow the maximum the lifter has set by now.
    val ranged = if (config.mode == TimerMode.NORWEGIAN) config.copy(heart = fourByFourGoal(model.heart.maximum)) else config
    val sessionConfig = model.state.knownCombos.forSession(ranged)
    val run = TimerRun(id = env.newId(), name = name, config = sessionConfig, calls = model.state.settings.timerCalls, startedAt = env.now, wod = wod, seed = seed, epoch = env.epoch, paceTarget = target)
    val (stopped, stopCmds) = stopRest(kept)
    val started = stopped.copy(timer = TimerState.Running(run), now = env.now)
    return started.copy(pendingStart = null) and stopCmds + listOf(Cmd.SaveTimer(run), schedule(model, run, env.now), Cmd.ShowTimer(timerNotice(run, env.now, model.state)))
}

/** How long "Start rounds" gives the lifter: the three short beeps still come before the round. */
private const val SKIP_WARMUP_SECONDS = 4

/**
 * "Start rounds" cuts the warm-up of a 4×4 short, "Finish" its cool-down: the block now ends here, and the rest of the
 * run follows from that. Paused, nothing moves.
 */
private fun skipPhase(model: Model, running: TimerState.Running, run: TimerRun, env: Env): Next {
    if (run.pausedAt != null) return model.only()
    val view = timerView(run.config, activeTime(run, env.now))
    val into = (view.phaseElapsed / 1000).toInt()
    return when (view.phase) {
        TimerPhase.WARMUP -> {
            val warmup = into + SKIP_WARMUP_SECONDS
            if (warmup >= run.config.warmup) return model.only()
            val cut = run.copy(config = run.config.copy(warmup = warmup))
            model.copy(timer = running.copy(run = cut), now = env.now) and
                listOf(Cmd.SaveTimer(cut), schedule(model, cut, env.now), Cmd.ShowTimer(timerNotice(cut, env.now, model.state)))
        }
        TimerPhase.COOLDOWN -> finishNaturally(model.copy(now = env.now), run.copy(config = run.config.copy(cooldown = into)), env)
        else -> model.only()
    }
}

/** The answer to the notification question came: the run that waited for it starts now. */
internal fun startPending(model: Model, env: Env): Next {
    val pending = model.pendingStart ?: return model.only()
    if (model.timer is TimerState.Running) return model.copy(pendingStart = null).only()
    return startTimer(model.copy(pendingStart = null), pending.config, pending.name, env, pending.wod, remember = false, target = pending.target)
}

/** A run of [wod] under its name, straight into the lead-in. Nothing happens while another run goes. */
internal fun startWod(model: Model, wod: Wod, env: Env, target: PaceTarget = PaceTarget.LAST): Next =
    if (model.timer is TimerState.Running) model.only() else startTimer(model, timerConfig(wod.timer), wodName(wod), env, wod, target = target)

/** "Not finished? Undo" and "Back": the run as it was before its last tap, with that tap's time gone too, and no rest skipped. */
fun undoneRun(run: TimerRun): TimerRun {
    val taps = maxOf(0, run.taps - 1)
    return run.copy(taps = taps, splits = run.splits.take(taps), restSkipped = null)
}

/** The rest a For Time WOD is in at [now], unless the lifter skipped it. Paused, it stands still. */
fun runRest(run: TimerRun, now: Long): WodRest? = runRest(run, timerView(run.config, activeTime(run, now)))

fun runRest(run: TimerRun, view: TimerView): WodRest? {
    val wod = run.wod ?: return null
    if (view.phase != TimerPhase.WORK || run.restSkipped == run.taps) return null
    return wodRest(wod, run.splits, view.elapsed / 1000.0)
}

/** When the rest [run] is in at [now] ends, in milliseconds after Start, pauses not counted. */
private fun restEndsAt(run: TimerRun, now: Long): Long? {
    val rest = runRest(run, now) ?: return null
    return LEAD_IN_MILLIS + ((run.splits.last() + rest.total) * 1000).toLong()
}

/** A tap, Back or "Skip rest" that starts or ends a rest plays its end, or no longer: the schedule follows. */
private fun restCuesAfter(model: Model, before: TimerRun, after: TimerRun, now: Long): List<Cmd> =
    if (after.pausedAt != null || restEndsAt(before, now) == restEndsAt(after, now)) emptyList() else listOf(schedule(model, after, now))

/** A tap moves a WOD's round card, and the notification with it. */
private fun noticeAfterTap(model: Model, before: TimerRun, after: TimerRun, now: Long): List<Cmd> {
    val notice = timerNotice(after, now, model.state)
    return if (notice == timerNotice(before, now, model.state)) emptyList() else listOf(Cmd.ShowTimer(notice))
}

/** The run goes without a history entry: ended in the lead-in, or discarded. The setup it came from shows again. */
private fun closeRun(model: Model, env: Env): Next =
    model.copy(timer = null, now = env.now) and listOf(Cmd.SaveTimer(null), Cmd.HideTimer)

/**
 * [session] goes into the history and its result shows, with the WOD it was a run of, and for a boxing
 * [run] the combinations it called up to [endedAt].
 */
private fun fileRun(model: Model, session: TimerSession, run: TimerRun, endedAt: Long, now: Long, undo: TimerRun? = null): Model {
    val totals = boxingTotalsOf(run, endedAt)
    val boxed = if (totals == null) session else session.copy(combos = totals.first, punches = totals.second)
    // Filed with what it most likely was; one already filed keeps what the lifter said.
    val sessions = model.state.timerSessions
    val activity = sessions.firstOrNull { it.id == boxed.id }?.activity ?: presetActivity(boxed, sessions)
    val counted = boxed.copy(activity = activity)
    return model.withState { state ->
        if (state.timerSessions.any { it.id == counted.id }) state else state.copy(timerSessions = listOf(counted) + state.timerSessions)
    }.copy(timer = TimerState.Finished(counted, run.wod, undo, at = now, combos = totals?.first), now = now)
}

/** The combinations a boxing [run] called up to [at] on the wall clock and the punches they asked for. Null for the other modes. */
fun boxingTotalsOf(run: TimerRun, at: Long): Pair<Int, Int>? {
    if (run.config.mode != TimerMode.BOXING) return null
    return boxingTotals(runCues(run), run.config.boxing?.own.orEmpty(), activeTime(run, at))
}

/** How many combinations a boxing [run] called up to [at] on the wall clock. Null for the other modes. */
fun combosCalled(run: TimerRun, at: Long): Int? = boxingTotalsOf(run, at)?.first

/** Every sound of [run], the same list its service plays and its screen shows the combinations of. */
fun runCues(run: TimerRun): List<TimerCue> = timerCues(run.config, run.calls, run.seed ?: 1)

/** How many combinations round [index] of [config] calls: the line under the pace in the round sheet. */
fun roundCalls(config: TimerConfig, calls: TimerCalls, index: Int): Int {
    val start = LEAD_IN_MILLIS + index * (config.work + config.rest) * 1000L
    val end = start + config.work * 1000L
    // The seed changes the count by a call or so, as long combinations take longer: "About" in the sheet.
    return comboCount(timerCues(config, calls, 1).filter { it.at in start until end })
}

/**
 * The run ran out by itself: it is filed as completed with the full time, at the moment it ran out.
 * The service plays the last beep and "Workout complete" before it goes, unless that moment is long past.
 */
private fun finishNaturally(model: Model, run: TimerRun, env: Env): Next {
    val endsAt = timerEndsAt(run)
    val session = timerSession(run, endsAt, finished = true) ?: return closeRun(model, env)
    val filed = fileRun(model, session, run, endsAt, env.now)
    val late = env.now - endsAt
    return if (late > TIMER_TAIL_MILLIS) filed and listOf(Cmd.SaveTimer(null), Cmd.HideTimer)
    else filed and listOf(Cmd.SaveTimer(null), Cmd.After(TIMER_TAIL_MILLIS - late, Msg.Timer.Release(run.id)))
}

/** When the phases change, after Start in milliseconds, with the vibration each one gets. */
private fun phaseChanges(config: TimerConfig): List<Pair<Long, List<Long>>> {
    val seconds = timerSeconds(config)
    val changes = mutableListOf<Pair<Long, List<Long>>>()
    when (config.mode) {
        TimerMode.TABATA, TimerMode.EMOM, TimerMode.BOXING -> {
            var at = 0L
            for (round in 1..config.rounds) {
                changes += at to TIMER_WORK_VIBRATION
                at += config.work * 1000L
                if (config.rest > 0 && round < config.rounds) {
                    changes += at to TIMER_REST_VIBRATION
                    at += config.rest * 1000L
                }
            }
        }
        TimerMode.NORWEGIAN -> {
            var at = 0L
            for (span in timerSpans(config)) {
                changes += at to if (span.phase == TimerPhase.WORK) TIMER_WORK_VIBRATION else TIMER_REST_VIBRATION
                at += span.millis
            }
        }
        TimerMode.AMRAP, TimerMode.FOR_TIME -> changes += 0L to TIMER_WORK_VIBRATION
    }
    if (seconds != null) changes += seconds * 1000L to TIMER_END_VIBRATION
    return changes.map { (at, pattern) -> LEAD_IN_MILLIS + at to pattern }
}

/**
 * What the service plays of [run] from [now] on: the cues still ahead, on the wall clock, and the
 * vibrations at the changes of phase when the haptics setting is on. The phone stays awake until the
 * run would end, plus the time its last words need.
 */
internal fun schedule(model: Model, run: TimerRun, now: Long): Cmd.ScheduleTimer {
    val active = activeTime(run, now)
    val zero = run.startedAt + run.paused
    // The end of a rest sounds like the start of work: three short beeps and a long one, then "Go".
    val restEnd = restEndsAt(run, now)
    val restCues = if (restEnd == null) emptyList() else buildList {
        if (run.calls.beeps) {
            for (before in listOf(3, 2, 1)) add(TimerCue(restEnd - before * 1000L, "beep"))
            add(TimerCue(restEnd, "beep-long"))
        }
        if (run.calls.phases) add(TimerCue(restEnd + VOICE_AFTER_BEEP, "go"))
    }
    val sounds = (runCues(run) + restCues).filter { it.at >= active }.sortedBy { it.at }.map { TimerSound(zero + it.at, it.sound) }
    // A boxing call is felt too, so a glance is not needed to know a new one came.
    val called = if (run.config.mode == TimerMode.BOXING) {
        runCues(run).filter { it.combo != null || soundCombo(it.sound) != null || isAgain(it.sound) }.map { it.at to TIMER_CALL_VIBRATION }
    } else {
        emptyList()
    }
    val changes = phaseChanges(run.config) + listOfNotNull(restEnd?.let { it to TIMER_WORK_VIBRATION }) + called
    val vibrations = if (!model.state.settings.haptics) emptyList()
    else changes.filter { it.first >= active }.sortedBy { it.first }.map { (at, pattern) -> TimerVibration(zero + at, pattern) }
    return Cmd.ScheduleTimer(sounds, vibrations, awakeUntil = timerEndsAt(run) + TIMER_TAIL_MILLIS)
}

/** "Work", "Round 3 of 8", "Paused": what a phase is called on the notification and the run screen. */
fun phaseName(phase: TimerPhase): String = when (phase) {
    TimerPhase.READY -> "Get ready"
    TimerPhase.WARMUP -> "Warm-up"
    TimerPhase.WORK -> "Work"
    TimerPhase.COOLDOWN -> "Cool-down"
    TimerPhase.REST -> "Rest"
    TimerPhase.DONE -> "Complete"
}

/**
 * What comes next, the same text as the PWA: during the lead-in the first phase with its length
 * ("Next: Work 20s", an open For Time "Next: Go"); during work the rest ("Next: Rest 10s") or, without
 * one, the next round; during a rest the next round. "Next: Last round" when the next round is the
 * last, "Last round" inside its work. Nothing in AMRAP and For Time once they run.
 */
fun nextText(run: TimerRun, view: TimerView): String? {
    val config = run.config
    if (view.phase == TimerPhase.READY) {
        return if (config.mode == TimerMode.FOR_TIME && config.work == 0) "Next: Go"
        else if (config.warmup > 0) "Next: Warm-up ${holdText(config.warmup)}" else "Next: Work ${holdText(config.work)}"
    }
    if (countsRoundsByTap(config.mode)) return null
    val nextRound = if (view.round + 1 == config.rounds) "Next: Last round" else "Next: Round ${view.round + 1}"
    return when (view.phase) {
        TimerPhase.WORK -> when {
            view.round == config.rounds && config.cooldown > 0 -> "Next: Cool-down ${holdText(config.cooldown)}"
            view.round == config.rounds -> "Last round"
            config.rest > 0 -> "Next: Rest ${holdText(config.rest)}"
            else -> nextRound
        }
        TimerPhase.REST -> nextRound
        else -> null
    }
}

/** "Round 3 of 8" for Tabata and EMOM, null where the lifter counts the rounds. */
fun roundText(run: TimerRun, round: Int): String? = if (countsRoundsByTap(run.config.mode)) null else "Round $round of ${run.config.rounds}"

/**
 * What a WOD's run shows under the ring: [heading], the one count of the round where there is one
 * ("Round 2 of 3"; an AMRAP counts on its button), and the [lines] of what to do. [current]: a For Time
 * ticks the items of its round off in order; the lines before it are done. [upNext]: a rest shows the
 * coming round, "Up next · Round 2 of 8". [exercises]: the exercise of each line, for its picture.
 */
data class RoundCard(
    val heading: String?,
    val lines: List<String>,
    val current: Int? = null,
    val upNext: Boolean = false,
    val exercises: List<String> = emptyList(),
)

/** The round card of [run] at [view], null for a plain timer. Exercises and the unit come from [state]. */
fun roundCard(run: TimerRun, view: TimerView, state: AppState): RoundCard? {
    val wod = run.wod ?: return null
    val find = { id: String -> state.findExercise(id) }
    val unit = state.settings.unit
    val round = wodRound(wod, run.taps, view.round)
    return when (wod.timer.mode) {
        TimerMode.AMRAP -> RoundCard(null, roundLines(wod, round, find, unit), exercises = roundExercises(wod, round, find))
        // Every item keeps its line, so the one to do now is found by its place. The round is in the
        // phase word; a rest shows what comes after it.
        TimerMode.FOR_TIME ->
            if (runRest(run, view) != null) RoundCard(
                if (wod.rounds > 1) "Up next · Round $round of ${wod.rounds}" else "Up next",
                wod.items.map { stepLine(wod, it, round, find, unit) },
                upNext = true,
                exercises = wod.items.map { it.exerciseId },
            )
            else RoundCard(null, wod.items.map { stepLine(wod, it, round, find, unit) }, current = wodStep(wod, run.taps), exercises = wod.items.map { it.exerciseId })
        else ->
            if (view.phase == TimerPhase.REST) {
                val next = view.round + 1
                RoundCard("Up next · Round $next of ${wod.timer.rounds}", roundLines(wod, next, find, unit), upNext = true, exercises = roundExercises(wod, next, find))
            } else RoundCard("Round $round of ${wod.timer.rounds}" + nextStation(wod, round, find), roundLines(wod, round, find, unit), exercises = roundExercises(wod, round, find))
    }
}

/** Stations change without a rest between them, so the coming one is named while there is time to get ready: " · next Plank". */
private fun nextStation(wod: Wod, round: Int, find: FindExercise): String {
    if (!wod.stations || round >= wod.timer.rounds) return ""
    return roundItems(wod, round + 1).singleOrNull()?.let { find(it.exerciseId) }?.let { " · next ${it.name}" }.orEmpty()
}

/** The exercises of [roundLines], line for line. */
private fun roundExercises(wod: Wod, round: Int, find: FindExercise): List<String> =
    roundItems(wod, round).map { it.exerciseId }.filter { find(it) != null }

private fun stepLine(wod: Wod, item: WodItem, round: Int, find: FindExercise, unit: WeightUnit): String =
    itemText(item, itemAmount(wod, item, round), find(item.exerciseId)?.name ?: "Deleted exercise", unit)

/**
 * The big button of a For Time WOD, which says what a tap means: [big] the item to do now, [small]
 * what comes after it ("tap when done · then 20 × Sit-ups", "then rest 2:00", "then round 3", or
 * "finishes the WOD"), [spoken] both for a screen reader.
 */
data class WodButton(val big: String, val small: String, val spoken: String)

fun wodButton(wod: Wod, taps: Int, state: AppState): WodButton {
    if (wod.items.isEmpty()) return WodButton("Done", "tap when finished", "Done")
    val find = { id: String -> state.findExercise(id) }
    val round = wodRound(wod, taps, 1)
    val at = wodStep(wod, taps)
    val line = stepLine(wod, wod.items[at], round, find, state.settings.unit)
    if (taps >= (wodSteps(wod) ?: 0) - 1) return WodButton(line, "tap when done · finishes the WOD", "$line done. That finishes the WOD.")
    val rest = wod.items.drop(at + 1).takeWhile(::isRest).sumOf { if (it.unit == WodUnit.SECONDS) it.amount else 0 }
    val next = when {
        rest > 0 -> "rest ${holdText(rest)}"
        (taps + 1) % tapsPerRound(wod) == 0 -> "round ${round + 1}"
        else -> stepLine(wod, wod.items[wodStep(wod, taps + 1)], round, find, state.settings.unit)
    }
    return WodButton(line, "tap when done · then $next", "$line done. Next: $next.")
}

enum class PaceTone { AHEAD, BEHIND, LEVEL }

const val FIRST_RUN = "First run: this sets your best"

/**
 * The line between the clock and the round card of a For Time or an AMRAP. [best]: "Best 12:40",
 * "Best 18 rounds", or "First run: this sets your best". [gap]: "12s ahead", "2 rounds behind", null
 * while there is nothing to measure against.
 */
data class PaceLine(val best: String, val gap: String? = null, val tone: PaceTone = PaceTone.LEVEL)

/**
 * How [run] at [view] stands against [best], live. Null in an EMOM or a Tabata, which have nothing
 * to beat. In the lead-in only the best: nothing has started yet. Paused, the view and so the gap stand still.
 */
fun paceLine(run: TimerRun, best: TimerSession?, view: TimerView): PaceLine? {
    val mode = run.wod?.timer?.mode
    if (mode != TimerMode.FOR_TIME && mode != TimerMode.AMRAP) return null
    if (best == null) return PaceLine(FIRST_RUN)
    val line = PaceLine("Best ${bestText(best)}")
    if (view.phase == TimerPhase.READY) return line
    val elapsed = view.elapsed / 1000.0
    if (mode == TimerMode.FOR_TIME) {
        val gap = liveGap(best, run.splits, elapsed) ?: return line
        return line.copy(gap = gapText(gap), tone = if (gap < 0) PaceTone.AHEAD else if (gap > 0) PaceTone.BEHIND else PaceTone.LEVEL)
    }
    val rounds = roundsGap(best, run.taps, elapsed) ?: return line
    return line.copy(gap = roundsGapText(rounds), tone = if (rounds > 0) PaceTone.AHEAD else if (rounds < 0) PaceTone.BEHIND else PaceTone.LEVEL)
}

/** A line under the result: [better] when it beat the best. */
data class ResultGap(val text: String, val better: Boolean)

/**
 * Under the result of a finished run, measured against the best before it: "12s faster than your
 * best", "1 round fewer than your best". Null without a best, or for a run that was not finished.
 */
fun resultGap(result: TimerSession, before: TimerSession?): ResultGap? {
    if (before == null || timerOutcome(result) != TimerOutcome.COMPLETED) return null
    if (result.config.mode == TimerMode.FOR_TIME) {
        val diff = result.seconds - before.seconds
        if (diff == 0) return ResultGap("Same time as your best", better = false)
        return ResultGap("${holdText(kotlin.math.abs(diff))} ${if (diff < 0) "faster" else "slower"} than your best", better = diff < 0)
    }
    if (result.config.mode != TimerMode.AMRAP) return null
    val diff = result.rounds - before.rounds
    if (diff == 0) return ResultGap("As many rounds as your best", better = false)
    val count = kotlin.math.abs(diff)
    return ResultGap("$count ${if (count == 1) "round" else "rounds"} ${if (diff > 0) "more" else "fewer"} than your best", better = diff > 0)
}

/**
 * The run's notification at [now]: the timer's name, the phase and round, and a chronometer that counts
 * the phase down (an open For Time counts up). A WOD's adds what to do in this round.
 *
 * It only changes at a change of phase or round, a pause, and once a minute for the bar (see
 * [noticeProgress]), so a tick sends it only then. Android throttles an app that posts a notification
 * too often, and a promoted one is the last to be posted every second: the chronometer does the ticking.
 */
fun timerNotice(run: TimerRun, now: Long, state: AppState): TimerNotice {
    val view = timerView(run.config, activeTime(run, now))
    val paused = run.pausedAt != null
    val card = roundCard(run, view, state)
    val wod = run.wod
    val rest = runRest(run, view)
    val round = when {
        card == null -> roundText(run, view.round)
        card.heading == null && wod != null && wod.timer.mode == TimerMode.FOR_TIME && wod.rounds > 1 -> "Round ${wodRound(wod, run.taps, 1)} of ${wod.rounds}"
        else -> card.heading
    }
    val phase = if (rest != null) "Rest" else phaseName(view.phase)
    // Boxing says what the round is about: "Round 2 of 6 · 2-punch combos", in a rest what comes next.
    val theme = if (run.config.mode != TimerMode.BOXING) null else boxingView(run.config, emptyList(), activeTime(run, now)).let { box ->
        // The non-stop finish of a round says so: "Round 2 of 6 · non-stop".
        if (box.focus == BoxingFocus.BURNOUT) "non-stop" else box.round.theme.title
    }
    val where = when {
        theme != null && view.phase == TimerPhase.WORK -> "$round · $theme"
        theme != null && view.phase == TimerPhase.REST -> "Rest · next: $theme"
        else -> listOfNotNull(phase, round.takeIf { view.phase == TimerPhase.WORK || view.phase == TimerPhase.REST || view.phase == TimerPhase.DONE }).joinToString(" · ")
    }
    // A rest counts down to its end, the For Time around it keeps counting up.
    val restEnd = restEndsAt(run, now)
    val left = view.phaseLeft
    val base = when {
        paused -> null
        restEnd != null -> run.startedAt + run.paused + restEnd
        left != null -> now + left
        else -> run.startedAt + run.paused + LEAD_IN_MILLIS
    }
    return TimerNotice(
        title = run.name,
        text = if (paused) "Paused · $where" else where,
        base = base,
        countDown = restEnd != null || left != null,
        paused = paused,
        toggleLabel = if (paused) "Resume" else "Pause",
        endLabel = "End",
        // Ticking items off, the notification names the one to do now.
        lines = card?.let { it.current?.let { at -> listOfNotNull(it.lines.getOrNull(at)) } ?: it.lines }.orEmpty(),
        chip = noticeChip(run, paused, countDown = restEnd != null || left != null),
        progress = noticeProgress(run.config, view),
    )
}

/** Android draws a bar of more segments than this as one: rounds then go in one segment each. */
const val MAX_NOTICE_SEGMENTS = 15

/**
 * The few characters of the status bar chip, where a countdown cannot say it. Null leaves the chip
 * to the chronometer: the time left of the lead-in, the work or the rest, or the time a For Time
 * has run. Paused there is no clock to show, so it says so. An open For Time of a WOD in rounds
 * says the round it is in ("R2/5"): the time it has run is on the notification itself.
 */
internal fun noticeChip(run: TimerRun, paused: Boolean, countDown: Boolean): String? {
    if (paused) return "Paused"
    if (countDown) return null
    val wod = run.wod ?: return null
    if (wod.timer.mode != TimerMode.FOR_TIME || wod.rounds <= 1) return null
    return "R${wodRound(wod, run.taps, 1)}/${wod.rounds}"
}

/**
 * The notification's bar: a segment per block of the timer in the colour the screen gives it, work
 * and rest. More blocks than Android draws ([MAX_NOTICE_SEGMENTS]) become a segment per round. None for
 * an open For Time, which has no end. The tracker is at the start of the block the run is in, or at the
 * last whole minute if that is later: the notification is posted again at each of these, never more often.
 */
fun noticeProgress(config: TimerConfig, view: TimerView): NoticeProgress? {
    if (timerSeconds(config) == null) return null
    val spans = timerSpans(config)
    val segments = if (spans.size <= MAX_NOTICE_SEGMENTS) {
        spans.map { NoticeSegment(seconds(it.millis), if (it.phase == TimerPhase.WORK) NoticeTone.WORK else NoticeTone.REST) }
    } else {
        // A rest belongs to the round before it. Very many rounds share a segment, so the bar keeps them all.
        val rounds = mutableListOf<Long>()
        for (span in spans) if (span.phase == TimerPhase.REST && rounds.isNotEmpty()) rounds[rounds.lastIndex] += span.millis else rounds += span.millis
        val per = (rounds.size + MAX_NOTICE_SEGMENTS - 1) / MAX_NOTICE_SEGMENTS
        rounds.chunked(per).map { NoticeSegment(seconds(it.sum()), NoticeTone.WORK) }
    }
    val blockStart = view.elapsed - view.phaseElapsed
    val minute = view.elapsed - view.elapsed % 60_000L
    val at = when (view.phase) {
        TimerPhase.READY -> 0
        TimerPhase.DONE -> segments.sumOf { it.seconds }
        else -> seconds(maxOf(blockStart, minute))
    }
    return NoticeProgress(segments, at)
}

private fun seconds(millis: Long): Int = (millis / 1000).toInt()

/**
 * The run kept in its file when the process ended. One that ran out meanwhile is filed in the history
 * and its result shows; one that still goes comes back with its sounds from now on.
 */
internal fun restoreTimer(model: Model, saved: TimerRun?, now: Long): Next {
    if (saved == null) return model.only()
    if (model.state.timerSessions.any { it.id == saved.id }) return model and Cmd.SaveTimer(null)
    if (isTimerOver(saved, now)) {
        val session = timerSession(saved, timerEndsAt(saved), finished = true) ?: return model and Cmd.SaveTimer(null)
        val filed = fileRun(model, session, saved, timerEndsAt(saved), now)
        val cmds = mutableListOf<Cmd>(Cmd.SaveTimer(null))
        if (filed.state != model.state) {
            cmds += Cmd.Save(filed.state)
            if (filed.health.enabled) cmds += healthFollows(model.state, filed.state)
        }
        return filed and cmds
    }
    val restored = model.copy(timer = TimerState.Running(saved))
    val sounds = if (saved.pausedAt == null) listOf(schedule(model, saved, now)) else emptyList()
    return restored and sounds + Cmd.ShowTimer(timerNotice(saved, now, model.state))
}

/** The "Voice" row of the boxing setup: the coach always calls, and of the rest only what boxing uses. */
fun boxingCallsSummary(calls: TimerCalls): String =
    (listOf("Combinations") + listOfNotNull(minutesPart(calls)?.replaceFirstChar { it.lowercase() }, "last 30 and 10 s".takeIf { calls.final }, "rounds and rest".takeIf { calls.phases }, "3-2-1 beeps".takeIf { calls.beeps }))
        .joinToString(", ")

private fun minutesPart(calls: TimerCalls): String? = when (calls.minutes) {
    0 -> null
    1 -> "Every minute"
    else -> "Every ${calls.minutes} min"
}

/** The calls in one line for the "Voice" row: "Every minute, halfway, last 30 s, rounds and rest, 3-2-1 beeps". */
fun callsSummary(calls: TimerCalls): String {
    val parts = buildList {
        minutesPart(calls)?.let(::add)
        if (calls.halfway) add("halfway")
        if (calls.final) add("last 30 s")
        if (calls.phases) add("rounds and rest")
        if (calls.beeps) add("3-2-1 beeps")
    }
    if (parts.isEmpty()) return "Voice off"
    return parts.joinToString(", ").replaceFirstChar { it.uppercase() }
}

/**
 * The seconds a wheel of the setup offers from [min] to [max]: every 5 s up to a minute, every 15 s up
 * to five, then whole minutes. [current] is always among them, also when it is off that grid.
 */
fun timerWheelSeconds(min: Int, max: Int, current: Int): List<Int> {
    val grid = buildList {
        var at = min
        while (at <= max) {
            add(at)
            at += when {
                at < 60 -> 5
                at < 300 -> 15
                else -> 60
            }
        }
    }
    return (grid + current).distinct().sorted()
}

/** The time cap of a For Time: off, or whole minutes up to an hour. [current] is always among them. */
fun timerCapSeconds(current: Int): List<Int> = (listOf(0) + (1..60).map { it * 60 } + current).distinct().sorted()
