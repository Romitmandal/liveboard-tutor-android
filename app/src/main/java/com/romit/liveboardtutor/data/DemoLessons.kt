package com.romit.liveboardtutor.data

object DemoLessons {
    const val PHOTOSYNTHESIS_ID = "photosynthesis_demo"

    val PHOTOSYNTHESIS_JSON = """
        {
          "lessonId": "photosynthesis_demo",
          "title": "Photosynthesis Basics",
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
                  "x": 0.08,
                  "y": 0.24,
                  "w": 0.36,
                  "h": 0.26,
                  "text": "Photo = Light",
                  "color": "#4F46E5",
                  "startFrac": 0.0,
                  "endFrac": 0.45
                },
                {
                  "id": "el_2",
                  "type": "arrow",
                  "x1": 0.44,
                  "y1": 0.37,
                  "x2": 0.56,
                  "y2": 0.37,
                  "color": "#10B981",
                  "startFrac": 0.45,
                  "endFrac": 0.6
                },
                {
                  "id": "el_3",
                  "type": "box",
                  "x": 0.56,
                  "y": 0.24,
                  "w": 0.36,
                  "h": 0.26,
                  "text": "Synthesis = Banana",
                  "color": "#059669",
                  "startFrac": 0.6,
                  "endFrac": 1.0
                },
                {
                  "id": "el_4",
                  "type": "text",
                  "x": 0.14,
                  "y": 0.62,
                  "w": 0.72,
                  "text": "Light ki help se apna khana banana",
                  "color": "#64748B",
                  "bold": true,
                  "startFrac": 0.78,
                  "endFrac": 1.0
                }
              ]
            },
            {
              "id": "step_2",
              "label": "Inputs → Leaf",
              "narration": "Paudhe ko 3 cheezein chahiye: Sunlight, Water (roots se), aur Carbon Dioxide (hawa se).",
              "audioFile": "step_2.mp3",
              "elements": [
                {
                  "id": "el_sun",
                  "type": "box",
                  "x": 0.06,
                  "y": 0.12,
                  "w": 0.28,
                  "h": 0.18,
                  "text": "Sunlight",
                  "color": "#D97706",
                  "startFrac": 0.0,
                  "endFrac": 0.24
                },
                {
                  "id": "el_h2o",
                  "type": "box",
                  "x": 0.06,
                  "y": 0.41,
                  "w": 0.28,
                  "h": 0.18,
                  "text": "Water (H₂O)",
                  "color": "#0284C7",
                  "startFrac": 0.18,
                  "endFrac": 0.42
                },
                {
                  "id": "el_co2",
                  "type": "box",
                  "x": 0.06,
                  "y": 0.70,
                  "w": 0.28,
                  "h": 0.18,
                  "text": "CO₂ (Air)",
                  "color": "#7C3AED",
                  "startFrac": 0.34,
                  "endFrac": 0.56
                },
                {
                  "id": "el_a1",
                  "type": "arrow",
                  "x1": 0.34,
                  "y1": 0.21,
                  "x2": 0.56,
                  "y2": 0.43,
                  "color": "#D97706",
                  "startFrac": 0.45,
                  "endFrac": 0.65
                },
                {
                  "id": "el_a2",
                  "type": "arrow",
                  "x1": 0.34,
                  "y1": 0.50,
                  "x2": 0.56,
                  "y2": 0.50,
                  "color": "#0284C7",
                  "startFrac": 0.50,
                  "endFrac": 0.70
                },
                {
                  "id": "el_a3",
                  "type": "arrow",
                  "x1": 0.34,
                  "y1": 0.79,
                  "x2": 0.56,
                  "y2": 0.57,
                  "color": "#7C3AED",
                  "startFrac": 0.55,
                  "endFrac": 0.75
                },
                {
                  "id": "el_leaf",
                  "type": "ellipse",
                  "x": 0.58,
                  "y": 0.28,
                  "w": 0.34,
                  "h": 0.44,
                  "text": "Chloroplast\n(Green Leaf)",
                  "color": "#059669",
                  "startFrac": 0.68,
                  "endFrac": 1.0
                }
              ]
            },
            {
              "id": "step_3",
              "label": "Final Equation",
              "narration": "Chloroplast in sab ko Glucose aur Oxygen me badal deta hai — yahi life ko support karta hai!",
              "audioFile": "step_3.mp3",
              "elements": [
                {
                  "id": "el_eq_title",
                  "type": "text",
                  "x": 0.1,
                  "y": 0.12,
                  "w": 0.8,
                  "text": "6CO₂ + 6H₂O + Light  →  C₆H₁₂O₆ + 6O₂",
                  "color": "#4F46E5",
                  "bold": true,
                  "startFrac": 0.0,
                  "endFrac": 0.35
                },
                {
                  "id": "el_hl",
                  "type": "highlight",
                  "x": 0.08,
                  "y": 0.24,
                  "w": 0.84,
                  "h": 0.02,
                  "color": "#10B981",
                  "startFrac": 0.28,
                  "endFrac": 0.52
                },
                {
                  "id": "el_glucose",
                  "type": "box",
                  "x": 0.10,
                  "y": 0.40,
                  "w": 0.35,
                  "h": 0.32,
                  "text": "Glucose\n(Plant Food)",
                  "color": "#059669",
                  "startFrac": 0.48,
                  "endFrac": 0.78
                },
                {
                  "id": "el_oxygen",
                  "type": "box",
                  "x": 0.55,
                  "y": 0.40,
                  "w": 0.35,
                  "h": 0.32,
                  "text": "Oxygen (O₂)\n(We Breathe)",
                  "color": "#0284C7",
                  "startFrac": 0.68,
                  "endFrac": 1.0
                }
              ]
            }
          ]
        }
    """.trimIndent()
}
