package com.yhy.autumnfloods.integration.kubejs;

import com.yhy.autumnfloods.AutumnFloods;
import com.yhy.autumnfloods.imprison.ImprisonService;
import com.yhy.autumnfloods.signal.SignalService;
import com.yhy.autumnfloods.circle.CircleService;

public final class CoreServices {
    public static final CoreServices INSTANCE = new CoreServices();

    private CoreServices() {}
    public com.yhy.autumnfloods.avada.AvadaService getAvada() { return com.yhy.autumnfloods.avada.AvadaService.INSTANCE; }
    public com.yhy.autumnfloods.skyfire.SkyFireService getSkyfire() { return com.yhy.autumnfloods.skyfire.SkyFireService.INSTANCE; }
    public com.yhy.autumnfloods.illusion.IllusionService getIllusion() { return com.yhy.autumnfloods.illusion.IllusionService.INSTANCE; }
    public com.yhy.autumnfloods.worldedit.WorldEditService getWorldedit() { return com.yhy.autumnfloods.worldedit.WorldEditService.INSTANCE; }

    public com.yhy.autumnfloods.guard.GuardService getGuard() { return com.yhy.autumnfloods.guard.GuardService.INSTANCE; }

    public com.yhy.autumnfloods.time.TimeService getTime() { return com.yhy.autumnfloods.time.TimeService.INSTANCE; }

    public ImprisonService getImprison() { return ImprisonService.INSTANCE; }

    public CircleService getCircle() { return CircleService.INSTANCE; }

    public SignalService getSignal() {
        return SignalService.INSTANCE;
    }

    public com.yhy.autumnfloods.ascend.AscendService getAscend() { return com.yhy.autumnfloods.ascend.AscendService.INSTANCE; }
    public com.yhy.autumnfloods.stealth.StealthService getStealth() { return com.yhy.autumnfloods.stealth.StealthService.INSTANCE; }

    public com.yhy.autumnfloods.chaos.ChaosService getChaos() { return com.yhy.autumnfloods.chaos.ChaosService.INSTANCE; }

    public com.yhy.autumnfloods.click.ClickService getClick() { return com.yhy.autumnfloods.click.ClickService.INSTANCE; }

    public com.yhy.autumnfloods.script.ScriptService getScript() { return com.yhy.autumnfloods.script.ScriptService.INSTANCE; }

    public com.yhy.autumnfloods.hex.PatternRewrite getPattern() { return com.yhy.autumnfloods.hex.PatternRewrite.INSTANCE; }

    public com.yhy.autumnfloods.visual.VisualService getVisual() { return com.yhy.autumnfloods.visual.VisualService.INSTANCE; }

    public com.yhy.autumnfloods.spawnban.SpawnBanService getSpawnban() { return com.yhy.autumnfloods.spawnban.SpawnBanService.INSTANCE; }

    public com.yhy.autumnfloods.flight.FlightService getFlight() { return com.yhy.autumnfloods.flight.FlightService.INSTANCE; }

    public com.yhy.autumnfloods.editor.EditorService getEditor() { return com.yhy.autumnfloods.editor.EditorService.INSTANCE; }

    public com.yhy.autumnfloods.silence.SilenceService getSilence() { return com.yhy.autumnfloods.silence.SilenceService.INSTANCE; }

    public com.yhy.autumnfloods.phase.PhaseService getPhase() { return com.yhy.autumnfloods.phase.PhaseService.INSTANCE; }

    public com.yhy.autumnfloods.view.ViewService getView() { return com.yhy.autumnfloods.view.ViewService.INSTANCE; }

    public com.yhy.autumnfloods.media.MediaService getMedia() { return com.yhy.autumnfloods.media.MediaService.INSTANCE; }

    public com.yhy.autumnfloods.ambit.AmbitService getAmbit() { return com.yhy.autumnfloods.ambit.AmbitService.INSTANCE; }

    public com.yhy.autumnfloods.lightning.LightningService getLightning() { return com.yhy.autumnfloods.lightning.LightningService.INSTANCE; }

    public com.yhy.autumnfloods.paralysis.ParalysisService getParalysis() { return com.yhy.autumnfloods.paralysis.ParalysisService.INSTANCE; }

    public com.yhy.autumnfloods.hex.DataService getData() { return com.yhy.autumnfloods.hex.DataService.INSTANCE; }

    public com.yhy.autumnfloods.notebook.NotebookService getNotebook() { return com.yhy.autumnfloods.notebook.NotebookService.INSTANCE; }

    public com.yhy.autumnfloods.observe.ObserveService getObserve() { return com.yhy.autumnfloods.observe.ObserveService.INSTANCE; }

    public com.yhy.autumnfloods.soul.SoulService getSoul() { return com.yhy.autumnfloods.soul.SoulService.INSTANCE; }

    public com.yhy.autumnfloods.count.CountService getCount() { return com.yhy.autumnfloods.count.CountService.INSTANCE; }

    public com.yhy.autumnfloods.apparition.ApparitionService getApparition() { return com.yhy.autumnfloods.apparition.ApparitionService.INSTANCE; }

    public com.yhy.autumnfloods.light.LightService getLight() { return com.yhy.autumnfloods.light.LightService.INSTANCE; }

    public com.yhy.autumnfloods.trial.TrialService getTrial() { return com.yhy.autumnfloods.trial.TrialService.INSTANCE; }
    public com.yhy.autumnfloods.spoiler.SpoilerService getSpoiler() { return com.yhy.autumnfloods.spoiler.SpoilerService.INSTANCE; }

    public String getVersion() {
        return AutumnFloods.VERSION;
    }
}
