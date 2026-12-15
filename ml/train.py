"""
Train a small Logistic Regression candidate-matching model and export it to ONNX.

This is an offline training script. Production prediction happens inside Java
through ONNX Runtime. The model never rejects a candidate automatically.
"""

from __future__ import annotations

import json
from pathlib import Path

import numpy as np
import pandas as pd
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import classification_report, confusion_matrix, f1_score, precision_score, recall_score
from sklearn.model_selection import train_test_split
from skl2onnx import convert_sklearn
from skl2onnx.common.data_types import FloatTensorType

ROOT = Path(__file__).resolve().parent
DATA_PATH = ROOT / "data" / "training_examples.csv"
MODEL_DIR = ROOT / "models"
BACKEND_MODEL_DIR = ROOT.parent / "backend" / "src" / "main" / "resources" / "models"

FEATURE_COLUMNS = [
    "skill_overlap",
    "required_coverage",
    "experience_fit",
    "location_match",
    "recency_score",
    "rejection_pressure",
    "interview_history",
    "prior_selected",
]


def build_synthetic_dataset(rows: int = 1200, seed: int = 42) -> pd.DataFrame:
    """Create labeled examples that resemble recruiter shortlist decisions.

    The labels are synthetic. They are useful for a classroom demonstration,
    not for claiming real hiring accuracy.
    """
    rng = np.random.default_rng(seed)
    skill_overlap = rng.uniform(0, 1, rows)
    required_coverage = np.clip(skill_overlap + rng.normal(0, 0.12, rows), 0, 1)
    experience_fit = rng.uniform(0, 1, rows)
    location_match = rng.choice([0.2, 0.6, 1.0], rows, p=[0.25, 0.25, 0.50])
    recency_score = rng.uniform(0, 1, rows)
    rejection_pressure = rng.uniform(0, 1, rows)
    interview_history = rng.uniform(0, 1, rows)
    prior_selected = rng.choice([0.0, 1.0], rows, p=[0.82, 0.18])

    score = (
        0.34 * required_coverage
        + 0.18 * skill_overlap
        + 0.16 * experience_fit
        + 0.10 * location_match
        + 0.08 * recency_score
        + 0.07 * interview_history
        + 0.10 * prior_selected
        - 0.12 * rejection_pressure
        + rng.normal(0, 0.08, rows)
    )
    label = (score >= 0.48).astype(int)

    return pd.DataFrame(
        {
            "skill_overlap": skill_overlap,
            "required_coverage": required_coverage,
            "experience_fit": experience_fit,
            "location_match": location_match,
            "recency_score": recency_score,
            "rejection_pressure": rejection_pressure,
            "interview_history": interview_history,
            "prior_selected": prior_selected,
            "shortlisted": label,
        }
    )


def load_training_frame() -> pd.DataFrame:
    DATA_PATH.parent.mkdir(parents=True, exist_ok=True)
    if DATA_PATH.exists():
        frame = pd.read_csv(DATA_PATH)
    else:
        frame = build_synthetic_dataset()
        frame.to_csv(DATA_PATH, index=False)
    missing = [column for column in FEATURE_COLUMNS + ["shortlisted"] if column not in frame.columns]
    if missing:
        raise ValueError(f"Training file is missing columns: {missing}")
    return frame


def train_and_export(frame: pd.DataFrame) -> dict:
    features = frame[FEATURE_COLUMNS].astype(np.float32)
    labels = frame["shortlisted"].astype(int)

    x_train, x_test, y_train, y_test = train_test_split(
        features, labels, test_size=0.25, random_state=42, stratify=labels
    )

    model = LogisticRegression(max_iter=400, class_weight="balanced")
    model.fit(x_train, y_train)
    predictions = model.predict(x_test)

    metrics = {
        "rows": int(len(frame)),
        "train_rows": int(len(x_train)),
        "test_rows": int(len(x_test)),
        "precision": round(float(precision_score(y_test, predictions, zero_division=0)), 4),
        "recall": round(float(recall_score(y_test, predictions, zero_division=0)), 4),
        "f1": round(float(f1_score(y_test, predictions, zero_division=0)), 4),
        "confusion_matrix": confusion_matrix(y_test, predictions).tolist(),
        "classification_report": classification_report(y_test, predictions, zero_division=0),
        "feature_columns": FEATURE_COLUMNS,
        "positive_label": "shortlisted_or_selected",
        "data_note": "Synthetic recruiter-style labels. Not real hiring outcomes.",
        "coefficients": model.coef_[0].astype(float).tolist(),
        "intercept": float(model.intercept_[0]),
    }

    onnx_model = convert_sklearn(
        model,
        initial_types=[("features", FloatTensorType([None, len(FEATURE_COLUMNS)]))],
        target_opset=12,
        options={id(model): {"zipmap": False}},
    )

    MODEL_DIR.mkdir(parents=True, exist_ok=True)
    BACKEND_MODEL_DIR.mkdir(parents=True, exist_ok=True)
    onnx_bytes = onnx_model.SerializeToString()
    (MODEL_DIR / "candidate_match.onnx").write_bytes(onnx_bytes)
    (BACKEND_MODEL_DIR / "candidate_match.onnx").write_bytes(onnx_bytes)
    (MODEL_DIR / "metrics.json").write_text(json.dumps(metrics, indent=2), encoding="utf-8")
    (BACKEND_MODEL_DIR / "model_coefficients.json").write_text(
        json.dumps(
            {
                "feature_columns": FEATURE_COLUMNS,
                "coefficients": metrics["coefficients"],
                "intercept": metrics["intercept"],
                "metrics": {
                    "precision": metrics["precision"],
                    "recall": metrics["recall"],
                    "f1": metrics["f1"],
                },
            },
            indent=2,
        ),
        encoding="utf-8",
    )
    return metrics


def main() -> None:
    frame = load_training_frame()
    metrics = train_and_export(frame)
    print("Training complete")
    print(f"Rows: {metrics['rows']}")
    print(f"Precision: {metrics['precision']}")
    print(f"Recall: {metrics['recall']}")
    print(f"F1: {metrics['f1']}")
    print("Confusion matrix:")
    print(metrics["confusion_matrix"])
    print("Saved ONNX model to", MODEL_DIR / "candidate_match.onnx")


if __name__ == "__main__":
    main()
