package com.viewcompose.publishing.smoke.worker

import com.viewcompose.preview.worker.PreviewWorkerHost
import java.io.File

fun execute(command: File) = PreviewWorkerHost.execute(command)
