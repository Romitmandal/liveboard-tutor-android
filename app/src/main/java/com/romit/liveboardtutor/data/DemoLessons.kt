package com.romit.liveboardtutor.data

object DemoLessons {
    const val PHOTOSYNTHESIS_ID = "photosynthesis_demo"
    const val PHOTOSYNTHESIS_VERSION = 2

    const val DIGESTION_NOTEBOOK_ID = "human_digestion_notebook_demo"
    const val DIGESTION_NOTEBOOK_VERSION = 1

    /**
     * Built-in v1.4.0 Living Notebook demo showcasing all 8 block types, ruled notebook paper,
     * Hinglish + Devanagari typography (Kalam + Atkinson Hyperlegible), line-by-line reveal,
     * and graceful NCERT diagram placeholder when ScienceDiagrams is not yet linked.
     */
    val DIGESTION_NOTEBOOK_JSON = """
        {
          "lessonId": "human_digestion_notebook_demo",
          "demoVersion": 1,
          "notebookVersion": 1,
          "title": "Life Processes: Human Digestion (Notebook)",
          "dwellMs": 800,
          "steps": [
            {
              "id": "nb_step_1",
              "label": "Intro & Mouth",
              "narration": "Aaj hum पाचन (Digestion) samjhenge: mouth me Salivary Amylase starch ko simple sugar me todta hai.",
              "durationMs": 9200,
              "dwellMs": 800,
              "words": [
                {"w": "Aaj", "startMs": 0, "endMs": 420},
                {"w": "hum", "startMs": 420, "endMs": 760},
                {"w": "पाचन", "startMs": 760, "endMs": 1350},
                {"w": "(Digestion)", "startMs": 1350, "endMs": 2050},
                {"w": "samjhenge:", "startMs": 2050, "endMs": 2850},
                {"w": "mouth", "startMs": 2950, "endMs": 3450},
                {"w": "me", "startMs": 3450, "endMs": 3800},
                {"w": "Salivary", "startMs": 3850, "endMs": 4650},
                {"w": "Amylase", "startMs": 4650, "endMs": 5450},
                {"w": "starch", "startMs": 5500, "endMs": 6150},
                {"w": "ko", "startMs": 6150, "endMs": 6500},
                {"w": "simple", "startMs": 6550, "endMs": 7150},
                {"w": "sugar", "startMs": 7150, "endMs": 7750},
                {"w": "me", "startMs": 7750, "endMs": 8100},
                {"w": "todta", "startMs": 8100, "endMs": 8600},
                {"w": "hai.", "startMs": 8600, "endMs": 9050}
              ],
              "blocks": [
                {
                  "id": "nb_h1",
                  "type": "heading",
                  "text": "मानव पाचन तंत्र (Human Digestion)",
                  "color": "#2F5D8C",
                  "startFrac": 0.0,
                  "endFrac": 0.24
                },
                {
                  "id": "nb_def1",
                  "type": "definition",
                  "term": "पाचन (Digestion)",
                  "text": "Complex food molecules ko simple, absorbable nutrients me todne ki process — biological catalysts yaani एंजाइम (Enzymes) ki madad se.",
                  "startFrac": 0.20,
                  "endFrac": 0.48
                },
                {
                  "id": "nb_p1",
                  "type": "paragraph",
                  "text": "Buccal cavity (mouth) me chewing surface area badhati hai aur saliva food ko geela karta hai taaki swallowing aasan ho.",
                  "startFrac": 0.46,
                  "endFrac": 0.68
                },
                {
                  "id": "nb_hl1",
                  "type": "highlightNote",
                  "text": "Salivary Amylase (Ptyalin): Starch → Maltose (simple sugar) yahin mouth me start ho jata hai!",
                  "speechAnchor": {"startWord": "Salivary", "endWord": "hai."},
                  "startFrac": 0.64,
                  "endFrac": 0.98
                }
              ]
            },
            {
              "id": "nb_step_2",
              "label": "Stomach & Diagram",
              "narration": "अमाशय (Stomach) me HCl, पेप्सीन aur Mucus teen milkar proteins ka digestion karte hain.",
              "durationMs": 9600,
              "dwellMs": 800,
              "words": [
                {"w": "अमाशय", "startMs": 0, "endMs": 700},
                {"w": "(Stomach)", "startMs": 700, "endMs": 1400},
                {"w": "me", "startMs": 1400, "endMs": 1750},
                {"w": "HCl,", "startMs": 1800, "endMs": 2450},
                {"w": "पेप्सीन", "startMs": 2550, "endMs": 3350},
                {"w": "aur", "startMs": 3350, "endMs": 3700},
                {"w": "Mucus", "startMs": 3750, "endMs": 4450},
                {"w": "teen", "startMs": 4500, "endMs": 5000},
                {"w": "milkar", "startMs": 5000, "endMs": 5700},
                {"w": "proteins", "startMs": 5750, "endMs": 6650},
                {"w": "ka", "startMs": 6650, "endMs": 7000},
                {"w": "digestion", "startMs": 7050, "endMs": 7950},
                {"w": "karte", "startMs": 7950, "endMs": 8650},
                {"w": "hain.", "startMs": 8650, "endMs": 9400}
              ],
              "blocks": [
                {
                  "id": "nb_sub1",
                  "type": "subheading",
                  "text": "1. अमाशय (Stomach) — Gastric Glands",
                  "color": "#3F7554",
                  "startFrac": 0.0,
                  "endFrac": 0.18
                },
                {
                  "id": "nb_bl1",
                  "type": "bulletList",
                  "items": [
                    {"id": "b1", "text": "HCl (Hydrochloric acid): Acidic medium banata hai jo pepsin ko activate karta hai aur germs maarta hai.", "speechAnchor": {"startWord": "HCl,"}},
                    {"id": "b2", "text": "पेप्सीन (Pepsin): Sirf acidic medium me proteins ko peptides me todta hai.", "speechAnchor": {"startWord": "पेप्सीन"}},
                    {"id": "b3", "text": "Mucus: Stomach ki inner lining ko HCl se damage hone se bachata hai.", "speechAnchor": {"startWord": "Mucus"}}
                  ],
                  "startFrac": 0.14,
                  "endFrac": 0.62
                },
                {
                  "id": "nb_diag1",
                  "type": "diagram",
                  "imagePath": "fig5_6_human_alimentary_canal.jpeg",
                  "caption": "Fig 5.6 — Human Alimentary Canal (NCERT Class 10)",
                  "aspectRatio": 1.32,
                  "startFrac": 0.56,
                  "endFrac": 0.96
                }
              ]
            },
            {
              "id": "nb_step_3",
              "label": "Small Intestine",
              "narration": "Small Intestine me complete digestion hota hai aur विली (Villi) nutrients absorb karti hain. Board Exam trap yaad rakhna!",
              "durationMs": 9000,
              "dwellMs": 800,
              "words": [
                {"w": "Small", "startMs": 0, "endMs": 520},
                {"w": "Intestine", "startMs": 520, "endMs": 1220},
                {"w": "me", "startMs": 1220, "endMs": 1520},
                {"w": "complete", "startMs": 1550, "endMs": 2250},
                {"w": "digestion", "startMs": 2250, "endMs": 3050},
                {"w": "hota", "startMs": 3050, "endMs": 3450},
                {"w": "hai", "startMs": 3450, "endMs": 3800},
                {"w": "aur", "startMs": 3800, "endMs": 4100},
                {"w": "विली", "startMs": 4150, "endMs": 4700},
                {"w": "(Villi)", "startMs": 4700, "endMs": 5300},
                {"w": "nutrients", "startMs": 5350, "endMs": 6100},
                {"w": "absorb", "startMs": 6100, "endMs": 6700},
                {"w": "karti", "startMs": 6700, "endMs": 7150},
                {"w": "hain.", "startMs": 7150, "endMs": 7600},
                {"w": "Board", "startMs": 7650, "endMs": 8050},
                {"w": "Exam", "startMs": 8050, "endMs": 8450},
                {"w": "trap!", "startMs": 8450, "endMs": 8900}
              ],
              "blocks": [
                {
                  "id": "nb_sub2",
                  "type": "subheading",
                  "text": "2. Small Intestine & Absorption",
                  "color": "#2F5D8C",
                  "startFrac": 0.0,
                  "endFrac": 0.22
                },
                {
                  "id": "nb_bl2",
                  "type": "bulletList",
                  "items": [
                    "Bile juice (Liver se): Acidic food ko alkaline banata hai aur fat globules ko emulsify karta hai.",
                    "Pancreatic enzymes: Trypsin (proteins) aur Lipase (emulsified fats) ko digest karte hain.",
                    "विली / दीर्घरोम (Villi): Finger-like projections jo absorption surface area kai guna badha dete hain."
                  ],
                  "startFrac": 0.16,
                  "endFrac": 0.68
                },
                {
                  "id": "nb_trap1",
                  "type": "examPoint",
                  "term": "Board Exam Trap",
                  "text": "Bile juice me KOI digestive enzyme nahi hota! Phir bhi fat digestion ke liye zaroori hai kyunki yeh emulsification + alkaline pH deta hai.",
                  "speechAnchor": {"startWord": "Board"},
                  "startFrac": 0.66,
                  "endFrac": 0.98
                }
              ]
            }
          ]
        }
    """.trimIndent()

    /**
     * Layered 3-step classroom demo board showcasing anti-LED matte palette colors,
     * open Kalam heading typography, speechAnchor + hybrid constant-pen-speed pacing,
     * two-stage outline-then-label drawing, and 800 ms dwell breathing room.
     */
    val PHOTOSYNTHESIS_JSON = """
        {
          "lessonId": "photosynthesis_demo",
          "demoVersion": 2,
          "title": "Photosynthesis Demo",
          "dwellMs": 800,
          "steps": [
            {
              "id": "step_1",
              "label": "Word Meaning",
              "narration": "Photosynthesis do words se bana hai: Photo matlab light, aur Synthesis matlab banana.",
              "audioFile": "step_1.mp3",
              "durationMs": 6400,
              "dwellMs": 800,
              "words": [
                {"w": "Photosynthesis", "startMs": 0, "endMs": 650},
                {"w": "do", "startMs": 650, "endMs": 950},
                {"w": "words", "startMs": 950, "endMs": 1350},
                {"w": "se", "startMs": 1350, "endMs": 1600},
                {"w": "bana", "startMs": 1600, "endMs": 2000},
                {"w": "hai:", "startMs": 2000, "endMs": 2350},
                {"w": "Photo", "startMs": 2400, "endMs": 2900},
                {"w": "matlab", "startMs": 2900, "endMs": 3350},
                {"w": "light,", "startMs": 3350, "endMs": 3850},
                {"w": "aur", "startMs": 3950, "endMs": 4250},
                {"w": "Synthesis", "startMs": 4250, "endMs": 4900},
                {"w": "matlab", "startMs": 4900, "endMs": 5400},
                {"w": "banana.", "startMs": 5400, "endMs": 6200}
              ],
              "elements": [
                {
                  "id": "el_title",
                  "type": "text",
                  "x": 0.06,
                  "y": 0.02,
                  "w": 0.88,
                  "text": "Photosynthesis",
                  "color": "#2D2D2D",
                  "bold": true,
                  "speechAnchor": {"startWord": "Photosynthesis", "endWord": "hai:"},
                  "startFrac": 0.0,
                  "endFrac": 0.25
                },
                {
                  "id": "el_1",
                  "type": "box",
                  "x": 0.06,
                  "y": 0.14,
                  "w": 0.37,
                  "h": 0.16,
                  "text": "Photo = Light",
                  "color": "#2F5D8C",
                  "triggerWord": "Photo",
                  "speechAnchor": {"startWord": "Photo", "endWord": "light,"},
                  "startFrac": 0.28,
                  "endFrac": 0.58
                },
                {
                  "id": "el_2",
                  "type": "arrow",
                  "x1": 0.43,
                  "y1": 0.22,
                  "x2": 0.57,
                  "y2": 0.22,
                  "color": "#3F7554",
                  "triggerWord": "aur",
                  "speechAnchor": {"startWord": "aur", "endWord": "Synthesis"},
                  "startFrac": 0.58,
                  "endFrac": 0.70
                },
                {
                  "id": "el_3",
                  "type": "box",
                  "x": 0.57,
                  "y": 0.14,
                  "w": 0.37,
                  "h": 0.16,
                  "text": "Synthesis = Banana",
                  "color": "#3F7554",
                  "triggerWord": "Synthesis",
                  "speechAnchor": {"startWord": "Synthesis", "endWord": "banana."},
                  "startFrac": 0.68,
                  "endFrac": 1.0
                }
              ]
            },
            {
              "id": "step_2",
              "label": "Role",
              "narration": "Leaf ke andar Chloroplast hota hai jo Sunlight, Water aur Carbon Dioxide ko combine karta hai.",
              "audioFile": "step_2.mp3",
              "durationMs": 7200,
              "dwellMs": 800,
              "words": [
                {"w": "Leaf", "startMs": 0, "endMs": 450},
                {"w": "ke", "startMs": 450, "endMs": 700},
                {"w": "andar", "startMs": 700, "endMs": 1100},
                {"w": "Chloroplast", "startMs": 1100, "endMs": 1850},
                {"w": "hota", "startMs": 1850, "endMs": 2200},
                {"w": "hai", "startMs": 2200, "endMs": 2500},
                {"w": "jo", "startMs": 2500, "endMs": 2800},
                {"w": "Sunlight,", "startMs": 2800, "endMs": 3500},
                {"w": "Water", "startMs": 3550, "endMs": 4050},
                {"w": "aur", "startMs": 4050, "endMs": 4300},
                {"w": "Carbon", "startMs": 4300, "endMs": 4800},
                {"w": "Dioxide", "startMs": 4800, "endMs": 5400},
                {"w": "ko", "startMs": 5400, "endMs": 5700},
                {"w": "combine", "startMs": 5700, "endMs": 6300},
                {"w": "karta", "startMs": 6300, "endMs": 6700},
                {"w": "hai.", "startMs": 6700, "endMs": 7100}
              ],
              "elements": [
                {
                  "id": "el_leaf",
                  "type": "ellipse",
                  "x": 0.55,
                  "y": 0.35,
                  "w": 0.39,
                  "h": 0.28,
                  "text": "Chloroplast\n(Leaf)",
                  "color": "#3F7554",
                  "triggerWord": "Chloroplast",
                  "speechAnchor": {"startWord": "Chloroplast", "endWord": "hai"},
                  "startFrac": 0.14,
                  "endFrac": 0.36
                },
                {
                  "id": "el_sun",
                  "type": "box",
                  "x": 0.06,
                  "y": 0.36,
                  "w": 0.27,
                  "h": 0.12,
                  "text": "Sunlight",
                  "color": "#B04A3C",
                  "triggerWord": "Sunlight",
                  "speechAnchor": {"startWord": "Sunlight,", "endWord": "Sunlight,"},
                  "startFrac": 0.38,
                  "endFrac": 0.52
                },
                {
                  "id": "el_water",
                  "type": "box",
                  "x": 0.06,
                  "y": 0.51,
                  "w": 0.27,
                  "h": 0.12,
                  "text": "H₂O + CO₂",
                  "color": "#2F5D8C",
                  "triggerWord": "Water",
                  "speechAnchor": {"startWord": "Water", "endWord": "Dioxide"},
                  "startFrac": 0.50,
                  "endFrac": 0.72
                },
                {
                  "id": "el_a1",
                  "type": "arrow",
                  "x1": 0.33,
                  "y1": 0.42,
                  "x2": 0.55,
                  "y2": 0.46,
                  "color": "#B04A3C",
                  "triggerWord": "combine",
                  "speechAnchor": {"startWord": "combine", "endWord": "karta"},
                  "startFrac": 0.76,
                  "endFrac": 0.88
                },
                {
                  "id": "el_a2",
                  "type": "arrow",
                  "x1": 0.33,
                  "y1": 0.57,
                  "x2": 0.55,
                  "y2": 0.51,
                  "color": "#2F5D8C",
                  "triggerWord": "combine",
                  "speechAnchor": {"startWord": "combine", "endWord": "hai."},
                  "startFrac": 0.80,
                  "endFrac": 0.94
                }
              ]
            },
            {
              "id": "step_3",
              "label": "Equation",
              "narration": "Result me plant ko milta hai Glucose food aur environment ko milti hai Oxygen!",
              "audioFile": "step_3.mp3",
              "durationMs": 6200,
              "dwellMs": 800,
              "words": [
                {"w": "Result", "startMs": 0, "endMs": 500},
                {"w": "me", "startMs": 500, "endMs": 800},
                {"w": "plant", "startMs": 800, "endMs": 1250},
                {"w": "ko", "startMs": 1250, "endMs": 1500},
                {"w": "milta", "startMs": 1500, "endMs": 1950},
                {"w": "hai", "startMs": 1950, "endMs": 2250},
                {"w": "Glucose", "startMs": 2300, "endMs": 2950},
                {"w": "food", "startMs": 2950, "endMs": 3400},
                {"w": "aur", "startMs": 3450, "endMs": 3750},
                {"w": "environment", "startMs": 3750, "endMs": 4500},
                {"w": "ko", "startMs": 4500, "endMs": 4750},
                {"w": "milti", "startMs": 4750, "endMs": 5200},
                {"w": "hai", "startMs": 5200, "endMs": 5450},
                {"w": "Oxygen!", "startMs": 5450, "endMs": 6100}
              ],
              "elements": [
                {
                  "id": "el_eq",
                  "type": "text",
                  "x": 0.04,
                  "y": 0.67,
                  "w": 0.92,
                  "text": "6CO₂ + 6H₂O + Light → C₆H₁₂O₆ + 6O₂",
                  "color": "#2F5D8C",
                  "bold": true,
                  "startMs": 80,
                  "speechAnchor": {"startWord": "Result", "endWord": "hai"},
                  "startFrac": 0.0,
                  "endFrac": 0.35
                },
                {
                  "id": "el_glu",
                  "type": "box",
                  "x": 0.06,
                  "y": 0.79,
                  "w": 0.40,
                  "h": 0.15,
                  "text": "Glucose (Food)",
                  "color": "#3F7554",
                  "triggerWord": "Glucose",
                  "speechAnchor": {"startWord": "Glucose", "endWord": "food"},
                  "startFrac": 0.37,
                  "endFrac": 0.66
                },
                {
                  "id": "el_oxy",
                  "type": "box",
                  "x": 0.54,
                  "y": 0.79,
                  "w": 0.40,
                  "h": 0.15,
                  "text": "Oxygen (O₂)",
                  "color": "#2F5D8C",
                  "triggerWord": "Oxygen",
                  "speechAnchor": {"startWord": "Oxygen!", "endWord": "Oxygen!"},
                  "startFrac": 0.72,
                  "endFrac": 1.0
                }
              ]
            }
          ]
        }
    """.trimIndent()
}
