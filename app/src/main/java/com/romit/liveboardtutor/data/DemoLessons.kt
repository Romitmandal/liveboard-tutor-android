package com.romit.liveboardtutor.data

object DemoLessons {
    const val PHOTOSYNTHESIS_ID = "photosynthesis_demo"
    const val PHOTOSYNTHESIS_VERSION = 2

    const val DIGESTION_NOTEBOOK_ID = "human_digestion_notebook_demo"
    const val DIGESTION_NOTEBOOK_VERSION = 2

    /**
     * Built-in v1.4.1 Living Notebook demo showcasing all classic + rich teacher writing blocks:
     * heading with marker underline, doodle icons, definition & paragraph with inline emphasis,
     * brace classification, NCERT diagram card, open notebook table, exam trap, versus comparison,
     * and hierarchical mindmap — with Hinglish + Devanagari typography.
     */
    val DIGESTION_NOTEBOOK_JSON = """
        {
          "lessonId": "human_digestion_notebook_demo",
          "demoVersion": 2,
          "notebookVersion": 2,
          "title": "Life Processes: Human Digestion (Rich Notes)",
          "dwellMs": 800,
          "steps": [
            {
              "id": "nb_step_1",
              "label": "Intro & Mouth",
              "narration": "Aaj hum पाचन (Digestion) samjhenge: mouth me Salivary Amylase starch ko simple sugar me todta hai.",
              "durationMs": 9600,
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
                {"w": "hai.", "startMs": 8600, "endMs": 9250}
              ],
              "blocks": [
                {
                  "id": "nb_h1",
                  "type": "heading",
                  "text": "मानव पाचन तंत्र (Human Digestion)",
                  "color": "#2F5D8C",
                  "startFrac": 0.0,
                  "endFrac": 0.22
                },
                {
                  "id": "nb_doodle_intro",
                  "type": "doodle",
                  "icon": "flask",
                  "caption": "Bio-catalysts: एंजाइम (Enzymes)",
                  "color": "#3F7554",
                  "startFrac": 0.16,
                  "endFrac": 0.30
                },
                {
                  "id": "nb_def1",
                  "type": "definition",
                  "term": "पाचन (Digestion)",
                  "text": "Complex food molecules ko simple, absorbable nutrients me todne ki process — biological catalysts yaani एंजाइम (Enzymes) ki madad se.",
                  "emphasis": ["absorbable nutrients", "एंजाइम"],
                  "startFrac": 0.24,
                  "endFrac": 0.56
                },
                {
                  "id": "nb_p1",
                  "type": "paragraph",
                  "text": "Buccal cavity (mouth) me chewing surface area badhati hai aur saliva food ko geela karta hai taaki swallowing aasan ho.",
                  "emphasis": ["surface area", "swallowing"],
                  "startFrac": 0.50,
                  "endFrac": 0.74
                },
                {
                  "id": "nb_hl1",
                  "type": "highlightNote",
                  "text": "Salivary Amylase (Ptyalin): Starch → Maltose (simple sugar) yahin mouth me start ho jata hai!",
                  "speechAnchor": {"startWord": "Salivary", "endWord": "hai."},
                  "startFrac": 0.68,
                  "endFrac": 0.98
                }
              ]
            },
            {
              "id": "nb_step_2",
              "label": "Gastric Glands",
              "narration": "अमाशय (Stomach) ki gastric glands se HCl, पेप्सीन aur Mucus teen milkar digestion karte hain.",
              "durationMs": 9800,
              "dwellMs": 800,
              "words": [
                {"w": "अमाशय", "startMs": 0, "endMs": 700},
                {"w": "(Stomach)", "startMs": 700, "endMs": 1400},
                {"w": "ki", "startMs": 1400, "endMs": 1700},
                {"w": "gastric", "startMs": 1700, "endMs": 2300},
                {"w": "glands", "startMs": 2300, "endMs": 2900},
                {"w": "se", "startMs": 2900, "endMs": 3250},
                {"w": "HCl,", "startMs": 3300, "endMs": 3950},
                {"w": "पेप्सीन", "startMs": 4050, "endMs": 4850},
                {"w": "aur", "startMs": 4850, "endMs": 5200},
                {"w": "Mucus", "startMs": 5250, "endMs": 5950},
                {"w": "teen", "startMs": 6000, "endMs": 6500},
                {"w": "milkar", "startMs": 6500, "endMs": 7200},
                {"w": "digestion", "startMs": 7250, "endMs": 8150},
                {"w": "karte", "startMs": 8150, "endMs": 8850},
                {"w": "hain.", "startMs": 8850, "endMs": 9600}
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
                  "id": "nb_brace1",
                  "type": "brace",
                  "braceTitle": "Gastric\nGlands\n(जठर ग्रंथि)",
                  "braceColor": "#3F7554",
                  "braceItems": [
                    "HCl — Acidic medium (pH ~1.5) banata hai, germs maarta hai",
                    "पेप्सीन (Pepsin) — Proteins ko peptides me todta hai",
                    "Mucus — Stomach lining ko acid se protect karta hai"
                  ],
                  "startFrac": 0.12,
                  "endFrac": 0.62
                },
                {
                  "id": "nb_doodle_warn",
                  "type": "doodle",
                  "icon": "warning",
                  "caption": "Bina Mucus ke HCl stomach wall ko damage kar sakta hai!",
                  "color": "#B04A3C",
                  "startFrac": 0.56,
                  "endFrac": 0.72
                },
                {
                  "id": "nb_diag1",
                  "type": "diagram",
                  "imagePath": "fig5_6_human_alimentary_canal.jpeg",
                  "caption": "Fig 5.6 — Human Alimentary Canal (NCERT Class 10)",
                  "aspectRatio": 1.32,
                  "startFrac": 0.66,
                  "endFrac": 0.98
                }
              ]
            },
            {
              "id": "nb_step_3",
              "label": "Enzymes Table",
              "narration": "Ab dekhte hain Digestive Enzymes table — kaun sa organ kaun sa enzyme banata hai. Board Exam trap yaad rakhna!",
              "durationMs": 11200,
              "dwellMs": 800,
              "words": [
                {"w": "Ab", "startMs": 0, "endMs": 420},
                {"w": "dekhte", "startMs": 420, "endMs": 1000},
                {"w": "hain", "startMs": 1000, "endMs": 1400},
                {"w": "Digestive", "startMs": 1450, "endMs": 2300},
                {"w": "Enzymes", "startMs": 2300, "endMs": 3100},
                {"w": "table", "startMs": 3100, "endMs": 3700},
                {"w": "kaun", "startMs": 3900, "endMs": 4400},
                {"w": "sa", "startMs": 4400, "endMs": 4700},
                {"w": "organ", "startMs": 4700, "endMs": 5300},
                {"w": "kaun", "startMs": 5300, "endMs": 5800},
                {"w": "sa", "startMs": 5800, "endMs": 6100},
                {"w": "enzyme", "startMs": 6100, "endMs": 6900},
                {"w": "banata", "startMs": 6900, "endMs": 7600},
                {"w": "hai.", "startMs": 7600, "endMs": 8100},
                {"w": "Board", "startMs": 8300, "endMs": 8900},
                {"w": "Exam", "startMs": 8900, "endMs": 9500},
                {"w": "trap", "startMs": 9500, "endMs": 10100},
                {"w": "yaad", "startMs": 10100, "endMs": 10550},
                {"w": "rakhna!", "startMs": 10550, "endMs": 11050}
              ],
              "blocks": [
                {
                  "id": "nb_sub2",
                  "type": "subheading",
                  "text": "2. Digestive Enzymes Summary",
                  "color": "#2F5D8C",
                  "startFrac": 0.0,
                  "endFrac": 0.16
                },
                {
                  "id": "nb_table_enz",
                  "type": "table",
                  "heading": "पाचन एंजाइम तालिका (Quick Revision)",
                  "headers": ["Organ", "Enzyme", "Action"],
                  "rows": [
                    ["Mouth", "Salivary Amylase", "Starch → Maltose"],
                    ["Stomach", "पेप्सीन (Pepsin)", "Proteins → Peptides"],
                    ["Pancreas", "Trypsin & Lipase", "Proteins & Emulsified Fats"],
                    ["Small Intestine", "Intestinal Juice", "Final absorption via विली (Villi)"]
                  ],
                  "emphasis": ["Maltose", "पेप्सीन", "Emulsified Fats", "विली"],
                  "startFrac": 0.12,
                  "endFrac": 0.74
                },
                {
                  "id": "nb_trap1",
                  "type": "examPoint",
                  "term": "Board Exam Trap",
                  "text": "Bile juice (Liver se) me KOI digestive enzyme nahi hota! Phir bhi fat digestion ke liye zaroori hai kyunki yeh emulsification + alkaline pH deta hai.",
                  "speechAnchor": {"startWord": "Board"},
                  "startFrac": 0.72,
                  "endFrac": 0.98
                }
              ]
            },
            {
              "id": "nb_step_4",
              "label": "Compare & Map",
              "narration": "Aerobic aur Anaerobic respiration ka difference aur Life Processes (जैव प्रक्रम) ka poora mind map dekho.",
              "durationMs": 11800,
              "dwellMs": 800,
              "words": [
                {"w": "Aerobic", "startMs": 0, "endMs": 850},
                {"w": "aur", "startMs": 850, "endMs": 1200},
                {"w": "Anaerobic", "startMs": 1250, "endMs": 2250},
                {"w": "respiration", "startMs": 2250, "endMs": 3300},
                {"w": "ka", "startMs": 3300, "endMs": 3650},
                {"w": "difference", "startMs": 3650, "endMs": 4650},
                {"w": "aur", "startMs": 4700, "endMs": 5050},
                {"w": "Life", "startMs": 5100, "endMs": 5650},
                {"w": "Processes", "startMs": 5650, "endMs": 6600},
                {"w": "(जैव", "startMs": 6650, "endMs": 7250},
                {"w": "प्रक्रम)", "startMs": 7250, "endMs": 8000},
                {"w": "ka", "startMs": 8000, "endMs": 8400},
                {"w": "poora", "startMs": 8400, "endMs": 9000},
                {"w": "mind", "startMs": 9000, "endMs": 9650},
                {"w": "map", "startMs": 9650, "endMs": 10300},
                {"w": "dekho.", "startMs": 10300, "endMs": 11400}
              ],
              "blocks": [
                {
                  "id": "nb_vs_resp",
                  "type": "versus",
                  "leftTitle": "Aerobic (ऑक्सीजन सहित)",
                  "leftColor": "#2F5D8C",
                  "leftItems": [
                    "Takes place in presence of O₂",
                    "Occurs in Cytoplasm + Mitochondria",
                    "High energy (~38 ATP)"
                  ],
                  "centerLabel": "VS",
                  "rightTitle": "Anaerobic (बिना ऑक्सीजन)",
                  "rightColor": "#B04A3C",
                  "rightItems": [
                    "Occurs in absence/lack of O₂",
                    "Cytoplasm only (e.g. Yeast / Muscle)",
                    "Low energy (~2 ATP)"
                  ],
                  "emphasis": ["Mitochondria", "~38 ATP", "~2 ATP"],
                  "startFrac": 0.0,
                  "endFrac": 0.44
                },
                {
                  "id": "nb_mm_life",
                  "type": "mindmap",
                  "root": "जैव प्रक्रम (Life Processes)",
                  "branches": [
                    {
                      "label": "Nutrition (पोषण)",
                      "color": "#3F7554",
                      "children": ["Autotrophic (Photosynthesis)", "Heterotrophic (Human Digestion)"]
                    },
                    {
                      "label": "Respiration (श्वसन)",
                      "color": "#2F5D8C",
                      "children": ["Aerobic (O₂ present)", "Anaerobic (Ethanol / Lactic acid)"]
                    },
                    {
                      "label": "Transport (परिवहन)",
                      "color": "#B04A3C",
                      "children": ["Heart & Blood (Arteries / Veins)", "Xylem (water) & Phloem (food)"]
                    },
                    {
                      "label": "Excretion (उत्सर्जन)",
                      "color": "#A67C2E",
                      "children": ["Kidney & Nephron filtration"]
                    }
                  ],
                  "startFrac": 0.42,
                  "endFrac": 0.90
                },
                {
                  "id": "nb_doodle_done",
                  "type": "doodle",
                  "icon": "check",
                  "caption": "Chapter Mind Map Ready — Board Exam Friendly!",
                  "color": "#3F7554",
                  "startFrac": 0.88,
                  "endFrac": 1.0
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
