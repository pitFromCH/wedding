/* =====================================================================
   Wedding content — single data source for both prototypes.
   Everything translatable is { de, fr, ar }. German is the fallback.
   NOTE (prototype): the guest list is readable in the browser. Real
   access protection is a separate, later piece of work.
   ===================================================================== */
(function () {
  'use strict';

  var C = {
    couple: { bride: 'Jana', groom: 'Claudio' },
    /* ISO date-time of the first event (used for the countdown) */
    date: '2027-08-07T14:00:00+02:00',
    rsvpBy: '2027-05-31',

    /* E-mail notification target (placeholder address) */
    mail: {
      to: 'jana.claudio@example.ch',
      subjectPrefix: '[Hochzeit Jana & Claudio]'
    },

    /* ------------------------------------------------------------ events */
    events: [
      {
        id: 'apero',
        date: '2027-08-07',
        time: '14:00',
        end: '17:00',
        img: 'venue-apero',
        /* photos for this event's gallery (names in shared/img, without .jpg) */
        gallery: ['gallery-01', 'gallery-02', 'gallery-03', 'gallery-04'],
        place: { de: 'Schloss Hünegg', fr: 'Château de Hünegg', ar: 'قصر هونيغ' },
        address: 'Staatsstrasse 52, 3652 Hilterfingen',
        mapUrl: 'https://www.google.com/maps/search/?api=1&query=Schloss+H%C3%BCnegg+Hilterfingen',
        title: { de: 'Apéro im Schlosspark', fr: 'Apéritif au parc du château', ar: 'حفل الاستقبال في حديقة القصر' },
        text: {
          de: 'Nach der Ziviltrauung am Vormittag stossen wir im Park von Schloss Hünegg direkt am Thunersee mit euch an – mit Blick auf die Berge, feinen Häppchen und hoffentlich viel Sonne.',
          fr: 'Après le mariage civil du matin, nous trinquerons avec vous dans le parc du château de Hünegg, au bord du lac de Thoune – avec vue sur les montagnes, de délicieux amuse-bouches et, espérons-le, beaucoup de soleil.',
          ar: 'بعد عقد القران المدني صباحًا، نرفع الكؤوس معكم في حديقة قصر هونيغ على ضفاف بحيرة تون – مع إطلالة على الجبال ومقبلات شهية، ونأمل الكثير من الشمس.'
        },
        program: [
          { time: '14:00', text: { de: 'Empfang im Schlosspark', fr: 'Accueil dans le parc du château', ar: 'الاستقبال في حديقة القصر' } },
          { time: '14:30', text: { de: 'Apéro riche mit regionalen Spezialitäten', fr: 'Apéritif dînatoire aux spécialités régionales', ar: 'ضيافة ومقبلات من أطباق المنطقة' } },
          { time: '15:30', text: { de: 'Gruppenfoto am Seeufer', fr: 'Photo de groupe au bord du lac', ar: 'صورة جماعية على ضفة البحيرة' } },
          { time: '17:00', text: { de: 'Ende des Apéros', fr: 'Fin de l’apéritif', ar: 'نهاية حفل الاستقبال' } }
        ],
        note: {
          de: 'Kleidung: sommerlich-elegant. Der Park hat Kieswege – bequeme Schuhe sind eine gute Idee.',
          fr: 'Tenue : élégante et estivale. Le parc a des allées de gravier – des chaussures confortables sont recommandées.',
          ar: 'اللباس: أنيق صيفي. ممرات الحديقة من الحصى، لذا ننصح بأحذية مريحة.'
        }
      },
      {
        id: 'hochzeit',
        date: '2027-08-07',
        time: '18:00',
        end: '02:00',
        img: 'venue-hochzeit',
        gallery: ['gallery-05', 'gallery-06', 'gallery-07', 'gallery-08'],
        place: { de: 'Trinkhalle Matten', fr: 'Trinkhalle de Matten', ar: 'قاعة ترينكهاله في ماتن' },
        address: 'Matten bei Interlaken',
        mapUrl: 'https://www.google.com/maps/search/?api=1&query=Trinkhalle+Matten+bei+Interlaken',
        title: { de: 'Hochzeitsfest', fr: 'Fête de mariage', ar: 'حفل الزفاف' },
        text: {
          de: 'Am Abend feiern wir in der Trinkhalle in Matten bei Interlaken: mit einer freien Trauung, einem langen Tisch voller Köstlichkeiten und einer Tanzfläche, die bis spät in die Nacht offen bleibt.',
          fr: 'Le soir, nous célébrerons à la Trinkhalle de Matten, près d’Interlaken : une cérémonie laïque, une longue table pleine de délices et une piste de danse ouverte jusque tard dans la nuit.',
          ar: 'في المساء نحتفل في قاعة ترينكهاله في ماتن قرب إنترلاكن: بمراسم زفاف رمزية، ومائدة طويلة عامرة بالأطايب، وحلبة رقص تبقى مفتوحة حتى ساعة متأخرة من الليل.'
        },
        program: [
          { time: '18:00', text: { de: 'Freie Trauung', fr: 'Cérémonie laïque', ar: 'مراسم الزفاف' } },
          { time: '19:00', text: { de: 'Nachtessen mit Reden', fr: 'Dîner et discours', ar: 'العشاء والكلمات' } },
          { time: '21:30', text: { de: 'Hochzeitstorte', fr: 'Gâteau de mariage', ar: 'كعكة الزفاف' } },
          { time: '22:00', text: { de: 'Tanz bis 02:00', fr: 'Danse jusqu’à 02:00', ar: 'الرقص حتى الساعة 02:00' } }
        ],
        note: {
          de: 'Wer lieber nicht selbst fährt: Um 02:15 fährt ein Shuttle nach Interlaken und Thun.',
          fr: 'Pour ceux qui préfèrent ne pas conduire : une navette part à 02:15 vers Interlaken et Thoune.',
          ar: 'لمن يفضّل عدم القيادة: حافلة نقل تنطلق الساعة 02:15 إلى إنترلاكن وتون.'
        }
      }
    ],

    /* ------------------------------------------------- holiday (Ferien) */
    ferien: {
      id: 'ferien',
      img: 'ferien',
      gallery: ['gallery-09', 'gallery-10', 'gallery-11', 'gallery-12'],
      from: '2027-08-09',
      to: '2027-08-16',
      resort: 'Borgo Segnaposto',
      title: { de: 'Ferien in der Toskana', fr: 'Vacances en Toscane', ar: 'عطلة في توسكانا' },
      region: { de: 'Val d’Orcia, Toskana (Platzhalter)', fr: 'Val d’Orcia, Toscane (exemple)', ar: 'فال دورتشا، توسكانا (مثال مؤقت)' },
      text: {
        de: 'Nach dem Fest reisen wir für eine Woche in die Toskana – und alle, die Lust haben, kommen mit: Sonne, Pasta und lange Abende unter Zypressen.',
        fr: 'Après la fête, nous partons une semaine en Toscane – et tous ceux qui en ont envie nous accompagnent : soleil, pâtes et longues soirées sous les cyprès.',
        ar: 'بعد الحفل نسافر لمدة أسبوع إلى توسكانا – وكل من يرغب مدعوّ لمرافقتنا: شمس ومعكرونة وأمسيات طويلة تحت أشجار السرو.'
      },
      stay: {
        de: 'Doppelzimmer und Familien-Apartments rund um einen Innenhof mit Pool. Richtpreis ca. CHF 120 pro Person und Nacht inkl. Frühstück – die Buchung organisieren wir gemeinsam.',
        fr: 'Chambres doubles et appartements familiaux autour d’une cour avec piscine. Prix indicatif env. CHF 120 par personne et par nuit, petit-déjeuner compris – nous organiserons la réservation ensemble.',
        ar: 'غرف مزدوجة وشقق عائلية حول فناء داخلي مع مسبح. السعر التقريبي نحو 120 فرنكًا سويسريًا للشخص في الليلة مع الفطور، وسننظّم الحجز معًا.'
      },
      travel: {
        de: 'Mit dem Auto über den Gotthard (ca. 7 Std. ab Thun), mit dem Zug via Mailand nach Florenz (ca. 6 Std.) oder per Flug nach Florenz bzw. Pisa. Wir bilden gerne Fahrgemeinschaften.',
        fr: 'En voiture par le Gothard (env. 7 h depuis Thoune), en train via Milan jusqu’à Florence (env. 6 h) ou en avion jusqu’à Florence ou Pise. Nous organiserons volontiers du covoiturage.',
        ar: 'بالسيارة عبر نفق غوتهارد (نحو 7 ساعات من تون)، أو بالقطار عبر ميلانو إلى فلورنسا (نحو 6 ساعات)، أو بالطائرة إلى فلورنسا أو بيزا. ويسعدنا تنظيم مشاركة السيارات.'
      }
    },

    /* ------------------------------------------------------- wish list */
    wishlist: [
      { id: 'kaffeemaschine', icon: 'cup', price: 650,
        title: { de: 'Kaffeemaschine', fr: 'Machine à café', ar: 'آلة قهوة' },
        text: { de: 'Eine Siebträger-Maschine für den perfekten Sonntagmorgen.', fr: 'Une machine à porte-filtre pour des dimanches matin parfaits.', ar: 'آلة إسبريسو لصباحات أحد مثالية.' } },
      { id: 'fondue', icon: 'pot', price: 120,
        title: { de: 'Fondue-Set', fr: 'Service à fondue', ar: 'طقم فوندو' },
        text: { de: 'Caquelon aus Gusseisen mit Rechaud und Gabeln.', fr: 'Caquelon en fonte avec réchaud et fourchettes.', ar: 'قدر فوندو من الحديد الزهر مع موقد وشوكات.' } },
      { id: 'tandem', icon: 'bike', price: 900,
        title: { de: 'Tandem-Velo', fr: 'Vélo tandem', ar: 'دراجة ترادفية' },
        text: { de: 'Für gemeinsame Ausflüge rund um den Thunersee.', fr: 'Pour des balades à deux autour du lac de Thoune.', ar: 'لنزهات مشتركة حول بحيرة تون.' } },
      { id: 'kochkurs', icon: 'heart', price: 240,
        title: { de: 'Pasta-Kochkurs zu zweit', fr: 'Cours de pâtes à deux', ar: 'دورة طبخ معكرونة لشخصين' },
        text: { de: 'Damit wir die Toskana nach Hause holen können.', fr: 'Pour ramener la Toscane à la maison.', ar: 'لنأخذ توسكانا معنا إلى البيت.' } },
      { id: 'bettwaesche', icon: 'gift', price: 180,
        title: { de: 'Leinen-Bettwäsche', fr: 'Linge de lit en lin', ar: 'أغطية سرير من الكتان' },
        text: { de: 'Natürlich, kühl im Sommer und wunderbar knittrig.', fr: 'Naturel, frais en été et joliment froissé.', ar: 'طبيعية ومنعشة في الصيف ومجعّدة بشكل جميل.' } },
      { id: 'olivenbaum', icon: 'leaf', price: 150,
        title: { de: 'Olivenbaum', fr: 'Olivier', ar: 'شجرة زيتون' },
        text: { de: 'Ein Stück Süden für unseren Balkon.', fr: 'Un peu de Sud pour notre balcon.', ar: 'قطعة من الجنوب لشرفتنا.' } },
      { id: 'weinkurs', icon: 'wine', price: 160,
        title: { de: 'Weinseminar', fr: 'Séminaire de dégustation', ar: 'ورشة تذوّق النبيذ' },
        text: { de: 'Ein Abend über Weine aus der Toskana.', fr: 'Une soirée consacrée aux vins de Toscane.', ar: 'أمسية عن نبيذ توسكانا.' } },
      { id: 'reisekasse', icon: 'plane', price: 100,
        title: { de: 'Beitrag an die Reisekasse', fr: 'Contribution au voyage', ar: 'مساهمة في صندوق السفر' },
        text: { de: 'Ein Abendessen mit Aussicht während unserer Toskana-Woche.', fr: 'Un dîner avec vue pendant notre semaine en Toscane.', ar: 'عشاء بإطلالة جميلة خلال أسبوعنا في توسكانا.' } }
    ],

    /* ----------------------------------------------------------- guests
       sections: any combination of 'apero', 'hochzeit', 'ferien', 'wunschliste' */
    /* Three invitation profiles. Login with the code (case-insensitive) or
       via link ?g=CODE. Sections not listed are hidden for that profile;
       the wish list is part of every invitation. */
    guests: [
      { code: 'APERO', name: 'Apero-Gast', maxPersons: 2,
        greeting: { de: 'Willkommen, Apéro-Gast', fr: 'Bienvenue, invité de l’apéritif', ar: 'أهلًا بضيف حفل الاستقبال' },
        sections: ['apero', 'wunschliste'] },
      { code: 'HOCHZEIT', name: 'Hochzeitsgast', maxPersons: 2,
        greeting: { de: 'Willkommen, Hochzeitsgast', fr: 'Bienvenue, invité du mariage', ar: 'أهلًا بضيف الزفاف' },
        sections: ['apero', 'hochzeit', 'wunschliste'] },
      { code: 'FERIEN', name: 'Hochzeits- und Feriengast', maxPersons: 2,
        greeting: { de: 'Willkommen, Hochzeits- und Feriengast', fr: 'Bienvenue, invité du mariage et des vacances', ar: 'أهلًا بضيف الزفاف والعطلة' },
        sections: ['apero', 'hochzeit', 'ferien', 'wunschliste'] }
    ]
  };

  /* ------------------------------------------------------- page texts
     Merged into the i18n dictionaries (keys used by data-i18n). */
  C.texts = {
    de: {
      'meta.title': 'Jana & Claudio · 7. August 2027',
      'couple.bride': 'Jana', 'couple.groom': 'Claudio', 'couple.amp': '&',
      'hero.pre': 'Wir heiraten',
      'hero.place': 'Thunersee & Interlaken · Berner Oberland',
      'hero.alt': 'Jana und Claudio im herbstlichen Wald',

      'story.eyebrow': 'wie alles begann',
      'story.title': 'Unsere Geschichte',
      'story.lead': 'Zwei Menschen, viele gemeinsame Wege – und jetzt der schönste davon.',
      'story.jana.role': 'Die Braut',
      'story.jana.text': 'Lacht am lautesten, plant am liebsten Reisen und findet überall ein Café mit Aussicht.',
      'story.claudio.role': 'Der Bräutigam',
      'story.claudio.text': 'Ruhig, neugierig und immer mit einer Thermoskanne Tee im Rucksack – für alle Fälle.',
      'story.1.date': '2016 · Erste Begegnung', 'story.1.title': 'Wo alles begann',
      'story.1.text': 'Ein Abendessen bei Freunden, zwei Teller Risotto und ein Gespräch, das bis weit nach Mitternacht dauerte.',
      'story.1.alt': 'Jana und Claudio beim Abendessen',
      'story.2.date': 'Winter · In den Bergen', 'story.2.title': 'Erste Abenteuer',
      'story.2.text': 'Kalte Nasen, verschneite Tannen und heisser Tee aus der Thermoskanne – seither gehört jeden Winter eine Tour zu zweit dazu.',
      'story.2.alt': 'Jana und Claudio im Schnee',
      'story.3.date': '2022 · Unterwegs', 'story.3.title': 'Seen, Städte, Schiffe',
      'story.3.text': 'Ob auf dem Vierwaldstättersee oder in fremden Gassen: Am liebsten entdecken wir die Welt gemeinsam.',
      'story.3.alt': 'Jana und Claudio auf einem Schiff',
      'story.4.date': '2025 · In der Wüste', 'story.4.title': 'Der Antrag',
      'story.4.text': 'Bei Sonnenaufgang in den Dünen ging Claudio auf die Knie. Jana sagte Ja, bevor er den Satz beenden konnte.',
      'story.4.alt': 'Claudio macht Jana in der Wüste einen Antrag',

      'apero.eyebrow': 'zum Anstossen', 'apero.title': 'Apéro im Schloss Hünegg', 'apero.tag': 'Apéro',
      'apero.alt': 'Jana und Claudio am Seeufer',
      'hochzeit.eyebrow': 'das Fest', 'hochzeit.title': 'Hochzeit in der Trinkhalle', 'hochzeit.tag': 'Hochzeit',
      'hochzeit.alt': 'Jana und Claudio auf einer Holzbank',

      'gallery.title': 'Galerie',
      'gallery.alt': 'Foto von Jana und Claudio',

      'party.eyebrow': 'an unserer Seite', 'party.title': 'Trauzeugen & Familie',
      'party.lead': 'Diese lieben Menschen stehen uns zur Seite – und helfen euch gerne bei Fragen oder Überraschungen.',
      'party.1.initials': 'LB', 'party.1.role': 'Trauzeugin', 'party.1.name': 'Lea Brunner',
      'party.1.text': 'Janas beste Freundin seit der ersten Klasse und Expertin für Überraschungen jeder Art.',
      'party.2.initials': 'LS', 'party.2.role': 'Trauzeuge', 'party.2.name': 'Luca Steiner',
      'party.2.text': 'Claudios Freund aus Studienzeiten – zuständig für Reden, Spiele und gute Laune.',
      'party.3.initials': 'P', 'party.3.role': 'Vater der Braut', 'party.3.name': 'Peter',
      'party.3.text': 'Kennt jede Antwort auf jede Frage zum Fest – oder findet sie heraus.',

      'rsvp.eyebrow': 'seid dabei', 'rsvp.title': 'An- und Abmeldung',
      'rsvp.lead': 'Bitte gebt uns bis am 31. Mai 2027 Bescheid. Ihr könnt eure Antwort jederzeit ändern.',

      'wish.eyebrow': 'mit Dank', 'wish.title': 'Wunschliste',
      'wish.lead': 'Das grösste Geschenk ist, dass ihr mit uns feiert. Wer uns trotzdem etwas schenken möchte, kann hier ein Geschenk reservieren.',

      'travel.eyebrow': 'so kommt ihr hin', 'travel.title': 'Anreise',
      'travel.lead': 'Beide Orte liegen im Berner Oberland und sind gut mit Zug und Bus erreichbar.',
      'travel.apero.title': 'Schloss Hünegg',
      'travel.apero.text': 'Staatsstrasse 52, 3652 Hilterfingen. Ab Bahnhof Thun mit dem Bus Nr. 21 bis «Hilterfingen, Hünegg» (ca. 12 Min.). Beim Schloss gibt es nur wenige Parkplätze.',
      'travel.hochzeit.title': 'Trinkhalle Matten',
      'travel.hochzeit.text': 'Matten bei Interlaken. Ab Bahnhof Interlaken West ca. 15 Minuten zu Fuss oder mit dem Bus Richtung Wilderswil. Parkplätze sind vorhanden.',
      'travel.hotel.title': 'Übernachten',
      'travel.hotel.text': 'In Interlaken gibt es Hotels in jeder Preisklasse. Ein kleines Zimmerkontingent ist reserviert (Platzhalter) – meldet euch bei uns.',
      'travel.note': '<strong>Mit dem Zug:</strong> Bern – Thun ca. 20 Min., Thun – Interlaken West ca. 30 Min. Den Fahrplan findet ihr auf sbb.ch.',

      'ferien.eyebrow': 'danach geht’s weiter', 'ferien.title': 'Ferien in der Toskana',
      'ferien.badge': 'Platzhalter – Resort noch nicht gebucht',
      'ferien.when': 'Zeitraum', 'ferien.stay': 'Unterkunft', 'ferien.travel': 'Anreise',
      'ferien.signup': 'Zur Anmeldung', 'ferien.alt': 'Jana und Claudio auf einem Boot',

      'footer.hash': '#JanaUndClaudio',
      'footer.made': 'Mit Liebe gemacht.',
      'footer.photos': 'Fotos: privat.',

      /* wedding3 (scrollytelling) */
      'w3.mono': 'J & C',
      'w3.scroll': 'Scrollen & entdecken',
      'w3.chapter': 'Kapitel',
      'w3.chapters': 'Alle Kapitel',
      'w3.menu': 'Menü',
      'w3.count.nights': 'Nächte in der Toskana',
      'w3.count.program': 'Programmpunkte',
      'w3.top': 'Nach oben',

      /* wedding4 (Fotoautomat & Collage) */
      'w4.mono': 'J & C',
      'w4.menu': 'Menü',
      'w4.sections': 'Unsere Einladung',
      'w4.date': '07.08.2027',
      'w4.married': 'heiraten',
      'w4.plaque': 'Merkt euch den Tag',
      'w4.open': 'Einladung öffnen',
      'w4.strip.alt': 'Fotostreifen von Jana und Claudio',
      'w4.invite': 'Einladung',
      'w4.listen': 'Klick zum Hören',
      'w4.play': 'Musik abspielen',
      'w4.pause': 'Musik anhalten',
      'w4.card.pre': 'Wir laden euch ein zur Hochzeit von',
      'w4.card.time': 'ab 14:00 Uhr',
      'w4.details': 'Details',
      'w4.details.lead': 'Wann, wo und wie – alles, was ihr für unseren Tag wissen müsst.',
      'w4.click': 'Hier klicken',
      'w4.rsvp.card': 'Um Antwort wird gebeten',
      'w4.withlove': 'In Liebe',
      'w4.cd.title': 'Countdown bis zu unserem grossen Tag!',
      'w4.when': 'Wann', 'w4.where': 'Wo',
      'w4.back': 'Zurück zur Einladung',
      'w4.contact': 'Fragen? Schreibt uns gerne an:',
      'w4.top': 'Nach oben'
    },
    fr: {
      'meta.title': 'Jana & Claudio · 7 août 2027',
      'hero.pre': 'Nous nous marions',
      'hero.place': 'Lac de Thoune & Interlaken · Oberland bernois',
      'hero.alt': 'Jana et Claudio dans une forêt d’automne',

      'story.eyebrow': 'comment tout a commencé',
      'story.title': 'Notre histoire',
      'story.lead': 'Deux personnes, de nombreux chemins partagés – et maintenant le plus beau d’entre eux.',
      'story.jana.role': 'La mariée',
      'story.jana.text': 'Rit le plus fort, adore planifier les voyages et trouve partout un café avec vue.',
      'story.claudio.role': 'Le marié',
      'story.claudio.text': 'Calme, curieux et toujours un thermos de thé dans le sac à dos – au cas où.',
      'story.1.date': '2016 · Première rencontre', 'story.1.title': 'Là où tout a commencé',
      'story.1.text': 'Un dîner chez des amis, deux assiettes de risotto et une conversation qui a duré bien après minuit.',
      'story.1.alt': 'Jana et Claudio au dîner',
      'story.2.date': 'Hiver · À la montagne', 'story.2.title': 'Premières aventures',
      'story.2.text': 'Nez gelés, sapins enneigés et thé chaud du thermos – depuis, chaque hiver a sa randonnée à deux.',
      'story.2.alt': 'Jana et Claudio dans la neige',
      'story.3.date': '2022 · En route', 'story.3.title': 'Lacs, villes et bateaux',
      'story.3.text': 'Sur le lac des Quatre-Cantons ou dans des ruelles inconnues : c’est ensemble que nous préférons découvrir le monde.',
      'story.3.alt': 'Jana et Claudio sur un bateau',
      'story.4.date': '2025 · Dans le désert', 'story.4.title': 'La demande',
      'story.4.text': 'Au lever du soleil, dans les dunes, Claudio s’est mis à genoux. Jana a dit oui avant même qu’il ait fini sa phrase.',
      'story.4.alt': 'Claudio demande Jana en mariage dans le désert',

      'apero.eyebrow': 'pour trinquer', 'apero.title': 'Apéritif au château de Hünegg', 'apero.tag': 'Apéritif',
      'apero.alt': 'Jana et Claudio au bord du lac',
      'hochzeit.eyebrow': 'la fête', 'hochzeit.title': 'Mariage à la Trinkhalle', 'hochzeit.tag': 'Mariage',
      'hochzeit.alt': 'Jana et Claudio sur un banc en bois',

      'gallery.title': 'Galerie',
      'gallery.alt': 'Photo de Jana et Claudio',

      'party.eyebrow': 'à nos côtés', 'party.title': 'Témoins & famille',
      'party.lead': 'Ces personnes chères nous accompagnent – et vous aident volontiers pour toute question ou surprise.',
      'party.1.role': 'Témoin de la mariée',
      'party.1.text': 'La meilleure amie de Jana depuis la première année d’école et experte en surprises de toutes sortes.',
      'party.2.role': 'Témoin du marié',
      'party.2.text': 'Ami de Claudio depuis les études – responsable des discours, des jeux et de la bonne humeur.',
      'party.3.role': 'Père de la mariée',
      'party.3.text': 'Connaît la réponse à chaque question sur la fête – ou la trouve.',

      'rsvp.eyebrow': 'soyez des nôtres', 'rsvp.title': 'Inscription',
      'rsvp.lead': 'Merci de nous répondre d’ici le 31 mai 2027. Vous pouvez modifier votre réponse à tout moment.',

      'wish.eyebrow': 'avec gratitude', 'wish.title': 'Liste de souhaits',
      'wish.lead': 'Le plus beau cadeau, c’est de fêter avec nous. Si vous souhaitez tout de même nous offrir quelque chose, vous pouvez réserver un cadeau ici.',

      'travel.eyebrow': 'pour venir', 'travel.title': 'Accès',
      'travel.lead': 'Les deux lieux se trouvent dans l’Oberland bernois et sont faciles d’accès en train et en bus.',
      'travel.apero.title': 'Château de Hünegg',
      'travel.apero.text': 'Staatsstrasse 52, 3652 Hilterfingen. Depuis la gare de Thoune, bus n° 21 jusqu’à « Hilterfingen, Hünegg » (env. 12 min). Peu de places de parc au château.',
      'travel.hochzeit.title': 'Trinkhalle de Matten',
      'travel.hochzeit.text': 'Matten près d’Interlaken. Depuis la gare d’Interlaken West, env. 15 minutes à pied ou en bus direction Wilderswil. Places de parc disponibles.',
      'travel.hotel.title': 'Hébergement',
      'travel.hotel.text': 'Interlaken offre des hôtels de toutes catégories. Un petit contingent de chambres est réservé (exemple) – contactez-nous.',
      'travel.note': '<strong>En train :</strong> Berne – Thoune env. 20 min, Thoune – Interlaken West env. 30 min. Horaires sur sbb.ch.',

      'ferien.eyebrow': 'et ensuite', 'ferien.title': 'Vacances en Toscane',
      'ferien.badge': 'Exemple – resort pas encore réservé',
      'ferien.when': 'Période', 'ferien.stay': 'Hébergement', 'ferien.travel': 'Voyage',
      'ferien.signup': 'Vers l’inscription', 'ferien.alt': 'Jana et Claudio sur un bateau',

      'footer.made': 'Fait avec amour.',
      'footer.photos': 'Photos : privées.',

      /* wedding3 (scrollytelling) */
      'w3.mono': 'J & C',
      'w3.scroll': 'Défilez et découvrez',
      'w3.chapter': 'Chapitre',
      'w3.chapters': 'Tous les chapitres',
      'w3.menu': 'Menu',
      'w3.count.nights': 'nuits en Toscane',
      'w3.count.program': 'moments au programme',
      'w3.top': 'Retour en haut',

      /* wedding4 (Fotoautomat & Collage) */
      'w4.mono': 'J & C',
      'w4.menu': 'Menu',
      'w4.sections': 'Notre invitation',
      'w4.date': '07.08.2027',
      'w4.married': 'se marient',
      'w4.plaque': 'Réservez la date',
      'w4.open': 'Ouvrir l’invitation',
      'w4.strip.alt': 'Bande photo de Jana et Claudio',
      'w4.invite': 'Invitation',
      'w4.listen': 'Cliquer pour écouter',
      'w4.play': 'Lancer la musique',
      'w4.pause': 'Arrêter la musique',
      'w4.card.pre': 'Nous vous invitons au mariage de',
      'w4.card.time': 'dès 14 h 00',
      'w4.details': 'Détails',
      'w4.details.lead': 'Quand, où et comment – tout ce qu’il faut savoir pour notre journée.',
      'w4.click': 'Cliquez ici',
      'w4.rsvp.card': 'Répondez, s’il vous plaît',
      'w4.withlove': 'Avec amour',
      'w4.cd.title': 'Compte à rebours jusqu’au grand jour !',
      'w4.when': 'Quand', 'w4.where': 'Où',
      'w4.back': 'Retour à l’invitation',
      'w4.contact': 'Des questions ? Écrivez-nous à :',
      'w4.top': 'Retour en haut'
    },
    ar: {
      'meta.title': 'جانا وكلاوديو · 7 أغسطس 2027',
      'couple.bride': 'جانا', 'couple.groom': 'كلاوديو', 'couple.amp': 'و',
      'hero.pre': 'سنتزوّج',
      'hero.place': 'بحيرة تون وإنترلاكن · منطقة برن الجبلية',
      'hero.alt': 'جانا وكلاوديو في غابة خريفية',

      'story.eyebrow': 'كيف بدأ كل شيء',
      'story.title': 'قصتنا',
      'story.lead': 'شخصان، ودروب كثيرة مشيناها معًا – والآن أجملها.',
      'story.jana.role': 'العروس',
      'story.jana.text': 'صاحبة أعلى ضحكة، تحب التخطيط للرحلات وتجد في كل مكان مقهى بإطلالة جميلة.',
      'story.claudio.role': 'العريس',
      'story.claudio.text': 'هادئ وفضولي، ويحمل دائمًا في حقيبته ترمس شاي – تحسّبًا لأي طارئ.',
      'story.1.date': '2016 · اللقاء الأول', 'story.1.title': 'حيث بدأ كل شيء',
      'story.1.text': 'عشاء عند أصدقاء، وطبقان من الريزوتو، وحديث امتدّ إلى ما بعد منتصف الليل بكثير.',
      'story.1.alt': 'جانا وكلاوديو على العشاء',
      'story.2.date': 'الشتاء · في الجبال', 'story.2.title': 'المغامرات الأولى',
      'story.2.text': 'أنوف باردة، وأشجار صنوبر مكسوّة بالثلج، وشاي ساخن من الترمس – ومنذ ذلك الحين صارت لنا كل شتاء رحلة لشخصين.',
      'story.2.alt': 'جانا وكلاوديو في الثلج',
      'story.3.date': '2022 · في الطريق', 'story.3.title': 'بحيرات ومدن وسفن',
      'story.3.text': 'سواء على بحيرة لوتسيرن أو في أزقة مدن غريبة: نحب أن نكتشف العالم معًا.',
      'story.3.alt': 'جانا وكلاوديو على متن سفينة',
      'story.4.date': '2025 · في الصحراء', 'story.4.title': 'طلب الزواج',
      'story.4.text': 'عند شروق الشمس بين الكثبان، جثا كلاوديو على ركبته. وقالت جانا «نعم» قبل أن يُكمل جملته.',
      'story.4.alt': 'كلاوديو يطلب يد جانا في الصحراء',

      'apero.eyebrow': 'لنرفع الكؤوس', 'apero.title': 'حفل الاستقبال في قصر هونيغ', 'apero.tag': 'استقبال',
      'apero.alt': 'جانا وكلاوديو على ضفة البحيرة',
      'hochzeit.eyebrow': 'الاحتفال', 'hochzeit.title': 'الزفاف في قاعة ترينكهاله', 'hochzeit.tag': 'الزفاف',
      'hochzeit.alt': 'جانا وكلاوديو على مقعد خشبي',

      'gallery.title': 'معرض الصور',
      'gallery.alt': 'صورة لجانا وكلاوديو',

      'party.eyebrow': 'إلى جانبنا', 'party.title': 'الشهود والعائلة',
      'party.lead': 'هؤلاء الأحبّة يقفون إلى جانبنا – ويسعدهم مساعدتكم في أي سؤال أو مفاجأة.',
      'party.1.role': 'شاهدة العروس', 'party.1.name': 'ليا برونر',
      'party.1.text': 'أعزّ صديقات جانا منذ الصف الأول، وخبيرة في المفاجآت بكل أنواعها.',
      'party.2.role': 'شاهد العريس', 'party.2.name': 'لوكا شتاينر',
      'party.2.text': 'صديق كلاوديو منذ أيام الدراسة – مسؤول عن الكلمات والألعاب والمزاج الجيد.',
      'party.3.role': 'والد العروس', 'party.3.name': 'بيتر',
      'party.3.text': 'يعرف الجواب عن كل سؤال يخص الحفل – أو يجده.',

      'rsvp.eyebrow': 'كونوا معنا', 'rsvp.title': 'تأكيد الحضور',
      'rsvp.lead': 'نرجو إبلاغنا قبل 31 مايو 2027. يمكنكم تعديل ردّكم في أي وقت.',

      'wish.eyebrow': 'مع الشكر', 'wish.title': 'قائمة الأمنيات',
      'wish.lead': 'أجمل هدية هي أن تحتفلوا معنا. ومن يرغب مع ذلك في إهدائنا شيئًا، يمكنه حجز هدية هنا.',

      'travel.eyebrow': 'كيف تصلون', 'travel.title': 'الوصول',
      'travel.lead': 'يقع المكانان في منطقة برن الجبلية، ويسهل الوصول إليهما بالقطار والحافلة.',
      'travel.apero.title': 'قصر هونيغ',
      'travel.apero.text': 'Staatsstrasse 52, 3652 Hilterfingen. من محطة قطار تون بالحافلة رقم 21 حتى محطة «Hilterfingen, Hünegg» (نحو 12 دقيقة). مواقف السيارات عند القصر قليلة.',
      'travel.hochzeit.title': 'قاعة ترينكهاله في ماتن',
      'travel.hochzeit.text': 'ماتن قرب إنترلاكن. من محطة Interlaken West نحو 15 دقيقة سيرًا على الأقدام أو بالحافلة باتجاه Wilderswil. تتوفر مواقف للسيارات.',
      'travel.hotel.title': 'الإقامة',
      'travel.hotel.text': 'في إنترلاكن فنادق لكل الميزانيات. حجزنا عددًا محدودًا من الغرف (مثال مؤقت) – تواصلوا معنا.',
      'travel.note': '<strong>بالقطار:</strong> برن – تون نحو 20 دقيقة، تون – Interlaken West نحو 30 دقيقة. المواعيد على sbb.ch.',

      'ferien.eyebrow': 'وبعد ذلك', 'ferien.title': 'عطلة في توسكانا',
      'ferien.badge': 'مثال مؤقت – لم يُحجز المنتجع بعد',
      'ferien.when': 'الفترة', 'ferien.stay': 'الإقامة', 'ferien.travel': 'السفر',
      'ferien.signup': 'إلى التسجيل', 'ferien.alt': 'جانا وكلاوديو على متن قارب',

      'footer.hash': '#جانا_وكلاوديو',
      'footer.made': 'صُنع بحب.',
      'footer.photos': 'الصور: خاصة.',

      /* wedding3 (scrollytelling) */
      'w3.mono': 'ج و ك',
      'w3.scroll': 'مرّر للاكتشاف',
      'w3.chapter': 'الفصل',
      'w3.chapters': 'كل الفصول',
      'w3.menu': 'القائمة',
      'w3.count.nights': 'ليالٍ في توسكانا',
      'w3.count.program': 'فقرات في البرنامج',
      'w3.top': 'العودة إلى الأعلى',

      /* wedding4 (Fotoautomat & Collage) */
      'w4.mono': 'ج و ك',
      'w4.menu': 'القائمة',
      'w4.sections': 'دعوتنا',
      'w4.date': '07.08.2027',
      'w4.married': 'سيتزوّجان',
      'w4.plaque': 'احفظوا هذا التاريخ',
      'w4.open': 'افتح الدعوة',
      'w4.strip.alt': 'شريط صور لجانا وكلاوديو',
      'w4.invite': 'الدعوة',
      'w4.listen': 'اضغط للاستماع',
      'w4.play': 'شغّل الموسيقى',
      'w4.pause': 'أوقف الموسيقى',
      'w4.card.pre': 'ندعوكم إلى حفل زفاف',
      'w4.card.time': 'ابتداءً من الساعة 14:00',
      'w4.details': 'التفاصيل',
      'w4.details.lead': 'متى وأين وكيف – كل ما تحتاجون معرفته عن يومنا.',
      'w4.click': 'اضغط هنا',
      'w4.rsvp.card': 'نرجو تأكيد الحضور',
      'w4.withlove': 'مع الحب',
      'w4.cd.title': 'العدّ التنازلي ليومنا الكبير!',
      'w4.when': 'متى', 'w4.where': 'أين',
      'w4.back': 'العودة إلى الدعوة',
      'w4.contact': 'لأي سؤال، راسلونا على:',
      'w4.top': 'العودة إلى الأعلى'
    }
  };

  window.WeddingContent = C;
})();
