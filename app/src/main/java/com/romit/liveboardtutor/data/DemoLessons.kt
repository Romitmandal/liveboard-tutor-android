package com.romit.liveboardtutor.data

object DemoLessons {
    const val PHOTOSYNTHESIS_ID = "photosynthesis_demo"

    /**
     * Layered 3-step demo board with timed word-by-word karaoke captions and
     * crisp 320 ms trigger-locked shape animations.
     */
    val PHOTOSYNTHESIS_JSON = """
        {
          "lessonId": "photosynthesis_demo",
          "title": "Photosynthesis Demo",
          "steps": [
            {
              "id": "step_1",
              "label": "Word Meaning",
              "narration": "Photosynthesis do words se bana hai: Photo matlab light, aur Synthesis matlab banana.",
              "audioFile": "step_1.mp3",
              "durationMs": 6400,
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
                  "id": "el_1",
                  "type": "box",
                  "x": 0.06,
                  "y": 0.05,
                  "w": 0.37,
                  "h": 0.19,
                  "text": "Photo = Light",
                  "color": "#4F46E5",
                  "triggerWord": "Photo",
                  "startFrac": 0.0,
                  "endFrac": 0.45
                },
                {
                  "id": "el_2",
                  "type": "arrow",
                  "x1": 0.43,
                  "y1": 0.145,
                  "x2": 0.57,
                  "y2": 0.145,
                  "color": "#10B981",
                  "triggerWord": "aur",
                  "startFrac": 0.45,
                  "endFrac": 0.6
                },
                {
                  "id": "el_3",
                  "type": "box",
                  "x": 0.57,
                  "y": 0.05,
                  "w": 0.37,
                  "h": 0.19,
                  "text": "Synthesis = Banana",
                  "color": "#059669",
                  "triggerWord": "Synthesis",
                  "startFrac": 0.6,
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
                  "type": "circle",
                  "x": 0.55,
                  "y": 0.30,
                  "w": 0.39,
                  "h": 0.32,
                  "text": "Chloroplast\n(Leaf)",
                  "color": "#059669",
                  "triggerWord": "Chloroplast",
                  "startFrac": 0.15,
                  "endFrac": 0.35
                },
                {
                  "id": "el_sun",
                  "type": "box",
                  "x": 0.06,
                  "y": 0.31,
                  "w": 0.25,
                  "h": 0.13,
                  "text": "Sunlight",
                  "color": "#D97706",
                  "triggerWord": "Sunlight",
                  "startFrac": 0.38,
                  "endFrac": 0.52
                },
                {
                  "id": "el_water",
                  "type": "box",
                  "x": 0.06,
                  "y": 0.47,
                  "w": 0.25,
                  "h": 0.13,
                  "text": "H₂O + CO₂",
                  "color": "#0284C7",
                  "triggerWord": "Water",
                  "startFrac": 0.50,
                  "endFrac": 0.65
                },
                {
                  "id": "el_a1",
                  "type": "arrow",
                  "x1": 0.31,
                  "y1": 0.375,
                  "x2": 0.54,
                  "y2": 0.44,
                  "color": "#D97706",
                  "triggerWord": "combine",
                  "startFrac": 0.72,
                  "endFrac": 0.85
                },
                {
                  "id": "el_a2",
                  "type": "arrow",
                  "x1": 0.31,
                  "y1": 0.535,
                  "x2": 0.54,
                  "y2": 0.48,
                  "color": "#0284C7",
                  "triggerWord": "combine",
                  "startFrac": 0.78,
                  "endFrac": 0.92
                }
              ]
            },
            {
              "id": "step_3",
              "label": "Equation",
              "narration": "Result me plant ko milta hai Glucose food aur environment ko milti hai Oxygen!",
              "audioFile": "step_3.mp3",
              "durationMs": 6200,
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
                  "x": 0.06,
                  "y": 0.67,
                  "w": 0.88,
                  "text": "6CO₂ + 6H₂O + Light  →  C₆H₁₂O₆ + 6O₂",
                  "color": "#4F46E5",
                  "bold": true,
                  "startMs": 100,
                  "startFrac": 0.0,
                  "endFrac": 0.3
                },
                {
                  "id": "el_glu",
                  "type": "box",
                  "x": 0.06,
                  "y": 0.78,
                  "w": 0.39,
                  "h": 0.16,
                  "text": "Glucose (Food)",
                  "color": "#059669",
                  "triggerWord": "Glucose",
                  "startFrac": 0.36,
                  "endFrac": 0.65
                },
                {
                  "id": "el_oxy",
                  "type": "box",
                  "x": 0.55,
                  "y": 0.78,
                  "w": 0.39,
                  "h": 0.16,
                  "text": "Oxygen (O₂)",
                  "color": "#0284C7",
                  "triggerWord": "Oxygen",
                  "startFrac": 0.72,
                  "endFrac": 1.0
                }
              ]
            }
          ]
        }
    """.trimIndent()
}
