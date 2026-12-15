"""
Retrain the matching model from seed examples plus recruiter decisions stored in MySQL.

Each time a recruiter shortlists, selects, or rejects a candidate, the Java backend
stores the feature snapshot in match_feedback. This script turns those decisions
into extra training rows, rebuilds the ONNX model, and copies it into the backend.
"""

from __future__ import annotations

import os

import pandas as pd
import pymysql

from train import DATA_PATH, FEATURE_COLUMNS, load_training_frame, train_and_export


def load_feedback() -> pd.DataFrame:
    connection = pymysql.connect(
        host=os.getenv("MYSQL_HOST", "localhost"),
        user=os.getenv("MYSQL_USER", "recruiterhub"),
        password=os.getenv("MYSQL_PASSWORD", "recruiterhub"),
        database=os.getenv("MYSQL_DATABASE", "recruiterhub"),
        cursorclass=pymysql.cursors.DictCursor,
    )
    query = """
        SELECT skill_overlap, required_coverage, experience_fit, location_match,
               recency_score, rejection_pressure, interview_history, prior_selected,
               shortlisted
        FROM match_feedback
        WHERE shortlisted IS NOT NULL
    """
    try:
        with connection.cursor() as cursor:
            cursor.execute(query)
            rows = cursor.fetchall()
    finally:
        connection.close()
    return pd.DataFrame(rows)


def main() -> None:
    seed = load_training_frame()
    feedback = load_feedback()
    if feedback.empty:
        print("No recruiter feedback rows found. Retraining from the seed dataset only.")
        combined = seed
    else:
        combined = pd.concat([seed, feedback[FEATURE_COLUMNS + ["shortlisted"]]], ignore_index=True)
        print(f"Added {len(feedback)} recruiter-reviewed rows.")
    combined.to_csv(DATA_PATH, index=False)
    metrics = train_and_export(combined)
    print("Retrain complete. Restart the backend to load the new ONNX model.")
    print(f"F1: {metrics['f1']}")


if __name__ == "__main__":
    main()
