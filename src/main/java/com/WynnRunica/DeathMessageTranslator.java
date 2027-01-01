package com.WynnRunica;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DeathMessageTranslator {

    private record Rule(Pattern pattern, String template, int mobGroup) {}

    private static final Pattern LEADING_ICONS = Pattern.compile("^((?:<em>|§(?:#[0-9a-fA-F]{6}|.))*)(.+)$");
    private static final Pattern COLOR_PREFIX = Pattern.compile("^((?:§(?:#[0-9a-fA-F]{6}|.))+)");

    private static final List<Rule> RULES = List.of(
            rule("^(.+?) was blown apart by a blast from (.+?)\\.?$", "%1$s разнесён взрывом на куски (%2$s)", 2),
            rule("^(.+?) was stomped by (.+?) like a grape\\.?$", "%1$s раздавлен как виноградина (%2$s)", 2),
            rule("^(.+?) was shown by (.+?) to their grave\\.?$", "%1$s провожён прямо в могилу (%2$s)", 2),
            rule("^(.+?) was removed from the physical plane by (.+?)\\.?$", "%1$s стёрт с физического плана (%2$s)", 2),
            rule("^(.+?) was removed from existence by (.+?)\\.?$", "%1$s стёрт из реальности (%2$s)", 2),
            rule("^(.+?) was excised from the world by (.+?)\\.?$", "%1$s вычеркнут из этого мира (%2$s)", 2),
            rule("^(.+?) was wholly expunged by (.+?)\\.?$", "%1$s полностью стёрт без следа (%2$s)", 2),
            rule("^(.+?)'s existence was redacted by (.+?)\\.?$", "Существование %1$s вымарано (%2$s)", 2),
            rule("^(.+?) was drained of their life by (.+?)\\.?$", "Из %1$s вытянута вся жизнь (%2$s)", 2),
            rule("^(.+?) lost their color to (.+?)\\.?$", "%1$s потерял все краски (%2$s)", 2),
            rule("^(.+?) was evaporated by the light of (.+?)\\.?$", "%1$s испарён ослепительным светом (%2$s)", 2),
            rule("^(.+?) was purified by (.+?)\\.?$", "%1$s очищен дотла (%2$s)", 2),
            rule("^(.+?) was trampled by (.+?)\\.?$", "%1$s затоптан насмерть (%2$s)", 2),
            rule("^(.+?) was clawed open by (.+?)\\.?$", "%1$s разорван когтями (%2$s)", 2),
            rule("^(.+?) was ripped to pieces by (.+?)\\.?$", "%1$s разорван на куски (%2$s)", 2),
            rule("^(.+?) was webbed up by (.+?)\\.?$", "%1$s опутан паутиной насмерть (%2$s)", 2),
            rule("^(.+?) was nibbled by (.+?)\\.?$", "%1$s обглодан (%2$s)", 2),
            rule("^(.+?) was gnawed through by (.+?)\\.?$", "%1$s прогрызен насквозь (%2$s)", 2),
            rule("^(.+?) was gobbled up by (.+?)\\.?$", "%1$s проглочен целиком (%2$s)", 2),
            rule("^(.+?) was roasted by (.+?)\\.?$", "%1$s изжарен заживо (%2$s)", 2),
            rule("^(.+?) was thwacked by (.+?)\\.?$", "%1$s сбит наповал (%2$s)", 2),
            rule("^(.+?) was cut through by (.+?)'s fangs\\.?$", "%1$s разорван клыками (%2$s)", 2),
            rule("^(.+?) was knocked dead by (.+?)'s apples\\.?$", "%1$s забит яблоками насмерть (%2$s)", 2),
            rule("^(.+?) was (.+?)'s nutrient source\\.?$", "%1$s стал питательной средой (%2$s)", 2),
            rule("^(.+?) is food for (.+?)'s brood\\.?$", "%1$s пошёл на корм выводку (%2$s)", 2),
            rule("^(.+?) was an easy meal for (.+?)\\.?$", "%1$s стал лёгкой добычей (%2$s)", 2),
            rule("^(.+?) was swallowed up by (.+?)\\.?$", "%1$s поглощён (%2$s)", 2),
            rule("^(.+?) saw the beauty of (.+?)\\.?$", "%1$s узрел смертельную красоту (%2$s)", 2),
            rule("^(.+?) stared too long into (.+?)\\.?$", "%1$s слишком долго смотрел в (%2$s)", 2),
            rule("^(.+?)'s soul now nourishes (.+?)\\.?$", "Душа %1$s теперь питает (%2$s)", 2),
            rule("^(.+?) was bashed into paste by (.+?)\\.?$", "%1$s превращается в лепёшку (%2$s)", 2),
            rule("^(.+?) was bashed by (.+?)\\.?$", "%1$s получает сокрушительный удар (%2$s)", 2),
            rule("^(.+?) got a new skull piercing from (.+?)\\.?$", "%1$s обзавёлся новой дыркой в черепе (%2$s)", 2),
            rule("^(.+?) was shot to death by (.+?)\\.?$", "%1$s изрешечён насмерть (%2$s)", 2),
            rule("^(.+?) was masterfully shot by (.+?)\\.?$", "%1$s сражён мастерским выстрелом (%2$s)", 2),
            rule("^(.+?) was shot down by (.+?)\\.?$", "%1$s подбит метким выстрелом (%2$s)", 2),
            rule("^(.+?) took a shortcut to death's door lead by (.+?)\\.?$", "%1$s срезал путь на тот свет (%2$s)", 2),
            rule("^(.+?) killed (.+?)-- oops, other way around, sorry\\.?$", "%1$s победил %2$s... ой, наоборот, извините", 2),
            rule("^(.+?) was clobbered by (.+?)\\.?$", "%1$s оглушён до смерти (%2$s)", 2),
            rule("^(.+?) had their skull shattered by (.+?)\\.?$", "Череп %1$s расколот вдребезги (%2$s)", 2),
            rule("^(.+?) has (.+?) to thank for their death\\.?$", "%1$s за свою смерть благодарит: %2$s", 2),
            rule("^(.+?) had their body minced by (.+?)\\.?$", "%1$s порублен в фарш (%2$s)", 2),
            rule("^(.+?) fell victim to (.+?)\\.?$", "%1$s становится жертвой (%2$s)", 2),
            rule("^(.+?) failed to evade (.+?)\\.?$", "%1$s не сумел уйти от атаки (%2$s)", 2),
            rule("^(.+?) failed to dodge (.+?)\\.?$", "%1$s не успел увернуться (%2$s)", 2),
            rule("^(.+?)'s nonsense was ended by (.+?)\\.?$", "Выходкам %1$s положен конец (%2$s)", 2),
            rule("^(.+?) was impaled by (.+?)\\.?$", "%1$s пронзён насквозь (%2$s)", 2),
            rule("^(.+?) became swiss cheese thanks to (.+?)\\.?$", "%1$s превратился в швейцарский сыр (%2$s)", 2),
            rule("^(.+?) was blown apart by (.+?)\\.?$", "%1$s разнесён взрывом на куски (%2$s)", 2),
            rule("^(.+?) was blasted apart by (.+?)\\.?$", "%1$s разнесён в клочья (%2$s)", 2),
            rule("^(.+?) was blasted by (.+?)\\.?$", "%1$s разнесён в клочья (%2$s)", 2),
            rule("^(.+?) was stomped by (.+?)\\.?$", "%1$s раздавлен в лепёшку (%2$s)", 2),
            rule("^(.+?) was cleaved in twain by (.+?)\\.?$", "%1$s разрублен надвое (%2$s)", 2),
            rule("^(.+?) was sniped by (.+?)\\.?$", "%1$s снят снайперским выстрелом (%2$s)", 2),
            rule("^(.+?) fell to the sorcery of (.+?)\\.?$", "%1$s пал от колдовства (%2$s)", 2),
            rule("^(.+?) had their anatomy refashioned by (.+?)\\.?$", "Анатомия %1$s перекроена заново (%2$s)", 2),
            rule("^(.+?) was turned into a corpse by (.+?)\\.?$", "%1$s превращён в труп (%2$s)", 2),
            rule("^(.+?) was de-animated by (.+?)\\.?$", "%1$s лишён жизни (%2$s)", 2),
            rule("^(.+?) had their soul shattered by (.+?)\\.?$", "Душа %1$s расколота (%2$s)", 2),
            rule("^(.+?) was converted into energy by (.+?)\\.?$", "%1$s обращён в чистую энергию (%2$s)", 2),
            rule("^(.+?) was outclassed in the arcane by (.+?)\\.?$", "%1$s превзойдён в тайной магии (%2$s)", 2),
            rule("^(.+?) became (.+?) food\\.?$", "%1$s стал кормом (%2$s)", 2),
            rule("^(.+?) was silenced by (.+?)\\.?$", "%1$s заставлен замолчать навсегда (%2$s)", 2),
            rule("^(.+?) learned how dangerous (.+?) could really be\\.?$", "%1$s на себе узнал, насколько опасен противник (%2$s)", 2),
            rule("^(.+?) was wrapped up by (.+?)\\.?$", "%1$s обмотан с ног до головы (%2$s)", 2),
            rule("^(.+?) was utterly obliterated by (.+?)\\.?$", "%1$s полностью уничтожен (%2$s)", 2),
            rule("^(.+?) succumbed to (.+?)'s venom\\.?$", "%1$s пал от смертельного яда (%2$s)", 2),
            rule("^(.+?) was weaker than (.+?)'s blows\\.?$", "%1$s не выстоял под ударами (%2$s)", 2),
            rule("^(.+?) was (.+?)'s target practice\\.?$", "%1$s послужил живой мишенью (%2$s)", 2),
            rule("^(.+?) was pecked by (.+?)\\.?$", "%1$s заклёван насмерть (%2$s)", 2),
            rule("^(.+?) was disintegrated by (.+?)\\.?$", "%1$s распылён на атомы (%2$s)", 2),
            rule("^(.+?) was cooked by (.+?)\\.?$", "%1$s зажарен до корочки (%2$s)", 2),
            rule("^(.+?) was cut through by (.+?)\\.?$", "%1$s рассечён пополам (%2$s)", 2),
            rule("^(.+?) had their chip pinched by (.+?)\\.?$", "%1$s раздавлен как щепка (%2$s)", 2),
            rule("^(.+?) was lasso'd by (.+?)\\.?$", "%1$s пойман на лассо (%2$s)", 2),
            rule("^(.+?) was gnawed on by (.+?)\\.?$", "%1$s обглодан до костей (%2$s)", 2),
            rule("^(.+?) was made a blood splatter by (.+?)\\.?$", "От %1$s осталось лишь мокрое место (%2$s)", 2),
            rule("^(.+?) was cleanly decapitated by (.+?)\\.?$", "%1$s чисто обезглавлен (%2$s)", 2),
            rule("^(.+?) ran out of energy against (.+?)\\.?$", "У %1$s иссякли силы в бою (%2$s)", 2),
            rule("^(.+?) was incinerated by (.+?)\\.?$", "%1$s испепелён дотла (%2$s)", 2),
            rule("^(.+?) was made a roaring flame by (.+?)\\.?$", "%1$s вспыхнул живым факелом (%2$s)", 2),
            rule("^(.+?) was fried by (.+?)\\.?$", "%1$s поджарен насквозь (%2$s)", 2),
            rule("^(.+?) was raptured by (.+?)\\.?$", "%1$s поглощён светом (%2$s)", 2),
            rule("^(.+?) fell to (.+?)'s grasp\\.?$", "%1$s пал в мёртвой хватке (%2$s)", 2),
            rule("^(.+?) was crushed by (.+?)\\.?$", "%1$s раздавлен (%2$s)", 2),
            rule("^(.+?) was slain by (.+?)\\.?$", "%1$s сражён (%2$s)", 2),
            rule("^(.+?) was killed by (.+?)\\.?$", "%1$s убит (%2$s)", 2),
            rule("^(.+?) was overwhelmed by (.+?)\\.?$", "%1$s смят натиском (%2$s)", 2),
            rule("^(.+?) thought they were out of the woods\\.?$", "%1$s думал, что уже в безопасности.", 0),
            rule("^(.+?) will be led across the river shortly\\.?$", "%1$s скоро переправят через реку.", 0),
            rule("^(.+?) has perished\\.?$", "%1$s погиб.", 0),
            rule("^(.+?) kicked the bucket\\.?$", "%1$s отбросил копыта.", 0),
            rule("^(.+?) was cooked alive\\.?$", "%1$s сварился заживо.", 0),
            rule("^(.+?) was cut in half\\.?$", "%1$s разрублен пополам.", 0),
            rule("^(.+?) failed to jump rope\\.?$", "%1$s не справился со скакалкой.", 0),
            rule("^(.+?) will need stitches\\.?$", "%1$s понадобятся швы.", 0),
            rule("^(.+?) was accursed\\.?$", "%1$s был проклят.", 0),
            rule("^(.+?) was torn limb from limb\\.?$", "%1$s разорван на части.", 0),
            rule("^(.+?) was ripped across realities\\.?$", "%1$s разорвало между мирами.", 0),
            rule("^(.+?) was absorbed into the Gaze From the Abyss\\.?$", "%1$s поглощён Взором из Бездны.", 0),
            rule("^(.+?) now walks a different dimension\\.?$", "%1$s теперь бродит в ином измерении.", 0),
            rule("^(.+?)'s boiling innards erupted out\\.?$", "Кипящие внутренности %1$s вырвались наружу.", 0),
            rule("^(.+?)'s flesh melted into molten wax\\.?$", "Плоть %1$s расплавилась, как воск.", 0),
            rule("^(.+?)'s body disassembled into chunks\\.?$", "Тело %1$s разлетелось на куски.", 0),
            rule("^(.+?)'s soul burst into flames\\.?$", "Душа %1$s вспыхнула пламенем.", 0),
            rule("^(.+?) couldn't handle the pressure\\.?$", "%1$s не выдержал давления.", 0),
            rule("^(.+?) was dragged into the void holes\\.?$", "%1$s затянуло в дыры Бездны.", 0),
            rule("^(.+?) dissolved into the hungry darkness\\.?$", "%1$s растворился в голодной тьме.", 0),
            rule("^(.+?) was dissolved into void gunk\\.?$", "%1$s растворился в жиже Бездны.", 0),
            rule("^(.+?) sprouted in corrupted bloom\\.?$", "%1$s пророс осквернённым цветом.", 0),
            rule("^(.+?) experienced sunstroke\\.?$", "%1$s получил солнечный удар.", 0),
            rule("^(.+?) was spaghettified\\.?$", "%1$s вытянуло в спагетти.", 0),
            rule("^(.+?) was buried beneath earth\\.?$", "%1$s погребён под землёй.", 0),
            rule("^(.+?) ceased adhereing to logic\\.?$", "%1$s перестал подчиняться логике.", 0),
            rule("^(.+?) learned not to peek over the walls\\.?$", "%1$s усвоил, что не стоит заглядывать за стены.", 0),
            rule("^(.+?) got septic sludge in a very inconvenient spot\\.?$", "%1$s угодил в крайне неприятную ядовитую жижу.", 0),
            rule("^(.+?) was ''arrested'''\\.?$", "%1$s был \"арестован\".", 0),
            rule("^Unfathomable rancor gushed from (.+?)\\.?$", "Непостижимая злоба хлынула из %1$s.", 0),
            rule("^Hatred found its home in (.+?)'s heart\\.?$", "Ненависть обрела дом в сердце %1$s.", 0)
    );

    private DeathMessageTranslator() {}

    private static Rule rule(String regex, String template, int mobGroup) {
        return new Rule(Pattern.compile(regex), template, mobGroup);
    }

    public static String translate(String text) {
        if (text == null || text.isBlank()) return null;
        String prefix = "";
        String body = text.trim();
        Matcher lead = LEADING_ICONS.matcher(body);
        if (lead.matches()) {
            prefix = lead.group(1);
            body = lead.group(2).trim();
        }
        if (body.length() < 12) return null;
        for (Rule rule : RULES) {
            Matcher matcher = rule.pattern.matcher(body);
            if (!matcher.matches()) continue;
            String victim = matcher.group(1).trim();
            if (victim.isEmpty() || victim.length() > 48) continue;
            if (rule.mobGroup == 0) {
                return prefix + String.format(rule.template, victim);
            }
            String mobRaw = matcher.group(rule.mobGroup).trim();
            if (mobRaw.isEmpty() || mobRaw.length() > 80) continue;
            String mobRu = translateMob(mobRaw);
            return prefix + String.format(rule.template, victim, mobRu);
        }
        return null;
    }

    private static String translateMob(String mobRaw) {
        String colorPrefix = "";
        String plain = mobRaw;
        Matcher colors = COLOR_PREFIX.matcher(mobRaw);
        if (colors.find()) {
            colorPrefix = colors.group(1);
            plain = mobRaw.substring(colors.end()).trim();
        }
        String resolved = NpcNameResolver.resolveNameplate(plain);
        if (resolved == null || resolved.isBlank()) return mobRaw;
        return colorPrefix + resolved;
    }
}
