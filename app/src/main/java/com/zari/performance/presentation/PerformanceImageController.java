package com.zari.performance.presentation;

import static com.zari.performance.domain.PerformanceImageType.POSTER;

import com.zari.common.auth.AuthUser;
import com.zari.common.auth.LoginUser;
import com.zari.common.auth.UserRole;
import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.common.response.ApiResponse;
import com.zari.performance.application.PerformanceImageService;
import com.zari.performance.domain.PerformanceImageErrorCode;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

@RestController
@RequiredArgsConstructor
public class PerformanceImageController {
    private final PerformanceImageService images;
    private final Optional<SellerIdProvider> sellers;

    public record UploadedPoster(String posterKey) {}

    @PostMapping(value = "/performances/posters", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UploadedPoster> uploadPoster(
            @LoginUser AuthUser user,
            @RequestPart(value = "file", required = false) MultipartFile file,
            MultipartHttpServletRequest request) {
        if (user.role() != UserRole.SELLER) {
            throw new BusinessException(CommonErrorCode.NO_PERMISSION);
        }
        var seller =
                sellers.map(SellerIdProvider::currentSeller)
                        .orElseThrow(() -> new BusinessException(CommonErrorCode.NO_PERMISSION));
        if (!seller.approved() || seller.sellerId() == null || seller.sellerId() <= 0) {
            throw new BusinessException(CommonErrorCode.NO_PERMISSION);
        }
        if (file == null
                || request.getMultiFileMap().size() != 1
                || request.getFiles("file").size() != 1) {
            throw new BusinessException(PerformanceImageErrorCode.INVALID_FILE);
        }
        return ApiResponse.ok(new UploadedPoster(images.upload(POSTER, seller.sellerId(), file)));
    }
}
