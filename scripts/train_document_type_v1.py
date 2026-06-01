"""Train BeamDocs document_type_v1 and export a TFLite asset.

This script intentionally consumes the Kotlin-generated contract and feature
CSV. It must not define its own label order or feature length.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
from typing import Any

os.environ.setdefault("CUDA_VISIBLE_DEVICES", "-1")
os.environ.setdefault("TF_CPP_MIN_LOG_LEVEL", "2")

import numpy as np
import pandas as pd
import tensorflow as tf
from sklearn.metrics import accuracy_score, confusion_matrix
from sklearn.model_selection import train_test_split


ROOT = Path(__file__).resolve().parents[1]
DEFAULT_CONTRACT = ROOT / "ml/document_type_v1/document_type_v1_contract.json"
DEFAULT_FEATURES = ROOT / "build/document_type_model/document_type_v1_train_features.csv"
DEFAULT_MODEL = ROOT / "app/src/main/assets/models/document_type_v1.tflite"
DEFAULT_METRICS = ROOT / "ml/document_type_v1/document_type_v1_metrics.json"


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Train document_type_v1.")
    parser.add_argument("--contract", type=Path, default=DEFAULT_CONTRACT)
    parser.add_argument("--features", type=Path, default=DEFAULT_FEATURES)
    parser.add_argument("--output", type=Path, default=DEFAULT_MODEL)
    parser.add_argument("--metrics", type=Path, default=DEFAULT_METRICS)
    parser.add_argument("--epochs", type=int, default=160)
    parser.add_argument("--seed", type=int, default=1307)
    return parser.parse_args()


def load_contract(path: Path) -> dict[str, Any]:
    contract = json.loads(path.read_text(encoding="utf-8"))
    required = {"model_version", "feature_version", "feature_length", "labels"}
    missing = sorted(required - set(contract))
    if missing:
        raise ValueError(f"Contract is missing required fields: {missing}")
    if not contract["labels"]:
        raise ValueError("Contract labels must not be empty")
    return contract


def load_features(path: Path, contract: dict[str, Any]) -> tuple[np.ndarray, np.ndarray, list[str], pd.DataFrame]:
    frame = pd.read_csv(path)
    labels = list(contract["labels"])
    feature_length = int(contract["feature_length"])
    feature_columns = [f"f_{index:03d}" for index in range(feature_length)]

    missing_columns = [column for column in ["case_id", "label", *feature_columns] if column not in frame.columns]
    if missing_columns:
        raise ValueError(f"Feature CSV is missing required columns: {missing_columns}")

    unknown_labels = sorted(set(frame["label"]) - set(labels))
    if unknown_labels:
        raise ValueError(f"Feature CSV contains labels outside the contract: {unknown_labels}")

    label_to_index = {label: index for index, label in enumerate(labels)}
    x = frame[feature_columns].to_numpy(dtype=np.float32)
    y = frame["label"].map(label_to_index).to_numpy(dtype=np.int64)
    return x, y, feature_columns, frame


def build_model(feature_length: int, label_count: int, seed: int) -> tf.keras.Model:
    tf.keras.utils.set_random_seed(seed)
    model = tf.keras.Sequential(
        [
            tf.keras.layers.Input(shape=(feature_length,), dtype=tf.float32),
            tf.keras.layers.Dense(48, activation="relu"),
            tf.keras.layers.Dropout(0.10),
            tf.keras.layers.Dense(24, activation="relu"),
            tf.keras.layers.Dense(label_count, activation="softmax"),
        ]
    )
    model.compile(
        optimizer=tf.keras.optimizers.Adam(learning_rate=0.01),
        loss="sparse_categorical_crossentropy",
        metrics=["accuracy"],
    )
    return model


def split_data(x: np.ndarray, y: np.ndarray, seed: int) -> tuple[np.ndarray, np.ndarray, np.ndarray, np.ndarray, str | None]:
    counts = np.bincount(y)
    if np.all(counts >= 2):
        return (*train_test_split(x, y, test_size=0.25, random_state=seed, stratify=y), None)

    warning = "insufficient_samples_per_class"
    return (*train_test_split(x, y, test_size=0.25, random_state=seed, stratify=None), warning)


def export_tflite(model: tf.keras.Model, output_path: Path) -> None:
    converter = tf.lite.TFLiteConverter.from_keras_model(model)
    converter.optimizations = [tf.lite.Optimize.DEFAULT]
    tflite_model = converter.convert()
    output_path.parent.mkdir(parents=True, exist_ok=True)
    output_path.write_bytes(tflite_model)


def validate_tflite(path: Path, feature_length: int, label_count: int) -> dict[str, Any]:
    interpreter = tf.lite.Interpreter(model_path=str(path))
    input_details = interpreter.get_input_details()
    output_details = interpreter.get_output_details()
    if len(input_details) != 1:
        raise ValueError(f"Expected one model input, got {len(input_details)}")
    if len(output_details) != 1:
        raise ValueError(f"Expected one model output, got {len(output_details)}")

    input_shape = [int(value) for value in input_details[0]["shape"]]
    output_shape = [int(value) for value in output_details[0]["shape"]]
    if input_shape[-1] != feature_length:
        raise ValueError(f"Expected input length {feature_length}, got shape {input_shape}")
    if output_shape[-1] != label_count:
        raise ValueError(f"Expected output count {label_count}, got shape {output_shape}")

    return {
        "input_shape": input_shape,
        "output_shape": output_shape,
        "input_dtype": str(input_details[0]["dtype"]),
        "output_dtype": str(output_details[0]["dtype"]),
    }


def labels_hash(labels: list[str]) -> str:
    return hashlib.sha256("\n".join(labels).encode("utf-8")).hexdigest()


def main() -> None:
    args = parse_args()
    contract = load_contract(args.contract)
    labels = list(contract["labels"])
    feature_length = int(contract["feature_length"])
    x, y, _, frame = load_features(args.features, contract)

    train_x, valid_x, train_y, valid_y, split_warning = split_data(x, y, args.seed)
    model = build_model(feature_length, len(labels), args.seed)
    history = model.fit(
        train_x,
        train_y,
        validation_data=(valid_x, valid_y),
        epochs=args.epochs,
        batch_size=8,
        verbose=0,
    )

    probabilities = model.predict(valid_x, verbose=0)
    predictions = probabilities.argmax(axis=1)
    matrix = confusion_matrix(valid_y, predictions, labels=list(range(len(labels))))
    export_tflite(model, args.output)
    tflite_contract = validate_tflite(args.output, feature_length, len(labels))

    per_class_counts = frame["label"].value_counts().reindex(labels, fill_value=0).to_dict()
    low_sample_labels = [label for label, count in per_class_counts.items() if int(count) < 3]
    warnings = []
    if split_warning:
        warnings.append(split_warning)
    if low_sample_labels:
        warnings.append("insufficient_samples_per_class")

    metrics = {
        "model_version": contract["model_version"],
        "feature_version": contract["feature_version"],
        "feature_length": feature_length,
        "asset_path": contract.get("asset_path", "models/document_type_v1.tflite"),
        "labels": labels,
        "labels_hash": labels_hash(labels),
        "seed": args.seed,
        "epochs": args.epochs,
        "train_examples": int(len(train_y)),
        "validation_examples": int(len(valid_y)),
        "per_class_counts": {label: int(count) for label, count in per_class_counts.items()},
        "warnings": sorted(set(warnings)),
        "validation_accuracy": float(accuracy_score(valid_y, predictions)),
        "validation_loss": float(history.history["val_loss"][-1]),
        "confusion_matrix": matrix.astype(int).tolist(),
        "tflite": tflite_contract,
        "tensorflow_version": tf.__version__,
    }

    args.metrics.parent.mkdir(parents=True, exist_ok=True)
    args.metrics.write_text(json.dumps(metrics, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    print(f"wrote {args.output}")
    print(f"wrote {args.metrics}")


if __name__ == "__main__":
    main()
