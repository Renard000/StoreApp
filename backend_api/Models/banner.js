import mongoose from "mongoose";
import { imageField } from "../utils/validation.js";

const bannerSchema = new mongoose.Schema(
    {
        image: imageField("L'image"),
    },
    { timestamps: true }
);

export const Banner = mongoose.model("Banner", bannerSchema);
