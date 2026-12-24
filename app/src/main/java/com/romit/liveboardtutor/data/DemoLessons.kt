package com.romit.liveboardtutor.data

object DemoLessons {
    const val PHOTOSYNTHESIS_ID = "photosynthesis_demo"

    /**
     * Layered 3-step demo board so previous steps remain visible (softly dimmed)
     * while the active step animates cleanly without overlapping boxes.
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
              "elements": [
                {
                  "id": "el_sun",
                  "type": "box",
                  "x": 0.06,
                  "y": 0.31,
                  "w": 0.25,
                  "h": 0.13,
                  "text": "Sunlight",
                  "color": "#D97706",
                  "startFrac": 0.0,
                  "endFrac": 0.26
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
                  "startFrac": 0.2,
                  "endFrac": 0.46
                },
                {
                  "id": "el_a1",
                  "type": "arrow",
                  "x1": 0.31,
                  "y1": 0.375,
                  "x2": 0.54,
                  "y2": 0.44,
                  "color": "#D97706",
                  "startFrac": 0.38,
                  "endFrac": 0.62
                },
                {
                  "id": "el_a2",
                  "type": "arrow",
                  "x1": 0.31,
                  "y1": 0.535,
                  "x2": 0.54,
                  "y2": 0.48,
                  "color": "#0284C7",
                  "startFrac": 0.44,
                  "endFrac": 0.68
                },
                {
                  "id": "el_leaf",
                  "type": "circle",
                  "x": 0.55,
                  "y": 0.30,
                  "w": 0.39,
                  "h": 0.32,
                  "text": "Chloroplast\n(Leaf)",
                  "color": "#059669",
                  "startFrac": 0.62,
                  "endFrac": 1.0
                }
              ]
            },
            {
              "id": "step_3",
              "label": "Equation",
              "narration": "Result me plant ko milta hai Glucose (food) aur environment ko milti hai Oxygen!",
              "audioFile": "step_3.mp3",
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
                  "startFrac": 0.0,
                  "endFrac": 0.38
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
                  "startFrac": 0.36,
                  "endFrac": 0.70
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
                  "startFrac": 0.64,
                  "endFrac": 1.0
                }
              ]
            }
          ]
        }
    """.trimIndent()
}
